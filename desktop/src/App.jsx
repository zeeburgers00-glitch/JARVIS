import { useCallback, useEffect, useMemo, useRef, useState } from "react";

const NAV = [
  ["overview", "⌂", "Overview"], ["chat", "◉", "Neural Chat"],
  ["agents", "✧", "Agent Network"], ["skills", "◇", "Skill Matrix"],
  ["memory", "▤", "Memory"], ["tasks", "◷", "Task Center"],
  ["settings", "⚙", "System Settings"],
];
const API_DEFAULT = "http://127.0.0.1:8000/api/v1";

function IconOrb({ small = false }) {
  return <div className={small ? "orb orb-small" : "orb"}><div className="orb-core" /><i /><b /></div>;
}

function speechMood(text) {
  const words = new Set((String(text).toLowerCase().match(/[a-z0-9']+/g) || []));
  if (["awesome", "zabardast", "excited", "amazing", "wow"].some(w => words.has(w))) return { pitch: 1.05, rate: 1.02 };
  if (["worried", "pareshan", "tension", "afraid", "mushkil"].some(w => words.has(w))) return { pitch: 0.88, rate: 0.90 };
  if (["sad", "upset", "dukh", "lonely", "tired", "thaka", "sleepy"].some(w => words.has(w))) return { pitch: 0.84, rate: 0.86 };
  if (["calm", "relax", "sukoon", "theek"].some(w => words.has(w))) return { pitch: 0.86, rate: 0.90 };
  if (["urgent", "jaldi", "focus", "serious"].some(w => words.has(w))) return { pitch: 0.94, rate: 0.95 };
  if (["happy", "khush", "great", "thanks", "shukriya"].some(w => words.has(w))) return { pitch: 0.98, rate: 0.98 };
  return { pitch: 0.92, rate: 0.94 };
}
function Panel({ title, eyebrow, action, children, className = "" }) {
  return <section className={`glass panel ${className}`}>
    <div className="panel-head"><div><span className="eyebrow">{eyebrow}</span><h3>{title}</h3></div>{action}</div>
    {children}
  </section>;
}
function Stat({ label, value, detail, tone = "" }) {
  return <div className="glass stat"><span className="eyebrow">{label}</span><strong className={tone}>{value}</strong><small>{detail}</small></div>;
}
function App() {
  const [page, setPage] = useState("overview");
  const [apiBase, setApiBase] = useState(() => localStorage.getItem("orion.apiBase") || API_DEFAULT);
  const [token, setToken] = useState("");
  const [status, setStatus] = useState("checking");
  const [health, setHealth] = useState(null);
  const [agents, setAgents] = useState([]);
  const [skills, setSkills] = useState([]);
  const [tasks, setTasks] = useState([]);
  const [models, setModels] = useState([]);
  const [memoryKey, setMemoryKey] = useState("");
  const [memories, setMemories] = useState([]);
  const [memoryUnlocked, setMemoryUnlocked] = useState(false);
  const [memoryQuery, setMemoryQuery] = useState("");
  const [memoryTitle, setMemoryTitle] = useState("");
  const [memoryContent, setMemoryContent] = useState("");
  const [memoryKind, setMemoryKind] = useState("note");
  const [messages, setMessages] = useState([{ role: "assistant", content: "ORION systems standing by. Connect your JARVIS backend, then tell me what you want to work on." }]);
  const [prompt, setPrompt] = useState("");
  const [privacy, setPrivacy] = useState("local_only");
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [lastSync, setLastSync] = useState("Not synced");
  const [voiceRepliesEnabled, setVoiceRepliesEnabled] = useState(() => localStorage.getItem("orion.voiceReplies") === "true");
  const [ambientEnabled, setAmbientEnabled] = useState(false);
  const [audioVolume, setAudioVolume] = useState(() => Number(localStorage.getItem("orion.audioVolume") || 24));
  const [speechLanguage, setSpeechLanguage] = useState(() => localStorage.getItem("orion.speechLanguage") || "en-US");
  const [voiceStatus, setVoiceStatus] = useState("Voice input uses the installed browser/OS speech service.");
  const audioRuntime = useRef({ context: null, master: null, ambience: [] });
  const recognitionRef = useRef(null);
  const chatEnd = useRef(null);

  const api = useCallback(async (path, options = {}) => {
    const headers = { "Content-Type": "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}), ...options.headers };
    const response = await fetch(`${apiBase.replace(/\/$/, "")}${path}`, { ...options, headers });
    if (!response.ok) {
      let detail = `HTTP ${response.status}`;
      try { const body = await response.json(); detail = body.detail || detail; } catch {}
      throw new Error(detail);
    }
    if (response.status === 204) return null;
    return response.json();
  }, [apiBase, token]);

  const refresh = useCallback(async () => {
    setStatus("checking");
    try {
      const h = await api("/health");
      setHealth(h);
      const results = await Promise.allSettled([
        api("/agents"), api("/skills"), api("/tasks?limit=20"), api("/ai/models")
      ]);
      if (results[0].status === "fulfilled") setAgents(results[0].value);
      if (results[1].status === "fulfilled") setSkills(results[1].value);
      if (results[2].status === "fulfilled") setTasks(results[2].value);
      if (results[3].status === "fulfilled") setModels(results[3].value);
      setStatus("online"); setLastSync(new Date().toLocaleTimeString());
      setNotice("");
    } catch (error) {
      setStatus("offline"); setHealth(null); setNotice(error.message);
    }
  }, [api]);

  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => { chatEnd.current?.scrollIntoView({ behavior: "smooth" }); }, [messages, busy]);

  const activeAgents = useMemo(() => agents.filter(a => a.status === "active").length, [agents]);
  const enabledSkills = useMemo(() => skills.filter(s => s.enabled).length, [skills]);

  async function sendMessage(event) {
    event.preventDefault();
    const text = prompt.trim();
    if (!text || busy) return;
    const next = [...messages, { role: "user", content: text }];
    setMessages(next); setPrompt(""); setBusy(true);
    playCue("listen");
    try {
      const result = await api("/ai/chat", { method: "POST", body: JSON.stringify({
        task_type: "chat", privacy_mode: privacy, device_tier: "standard",
        messages: next.map(m => ({ role: m.role, content: m.content })), max_tokens: 700, temperature: 0.4
      }) });
      setMessages([...next, { role: "assistant", content: result.content, meta: `${result.provider} · ${result.model_id}` }]);
      playCue("ready");
      speakReply(result.content, text);
    } catch (error) {
      setMessages([...next, { role: "assistant", content: `I couldn't complete that request: ${error.message}. Check backend availability, provider configuration, and privacy mode.`, error: true }]);
      playCue("error");
    } finally { setBusy(false); }
  }

  async function toggleAgent(agent) {
    try {
      await api(`/agents/${agent.id}/${agent.status === "active" ? "stop" : "start"}`, { method: "POST" });
      await refresh();
    } catch (error) { setNotice(error.message); }
  }
  async function toggleSkill(skill) {
    try {
      await api(`/skills/${skill.skill_id}/${skill.enabled ? "disable" : "enable"}`, { method: "POST" });
      await refresh();
    } catch (error) { setNotice(error.message); }
  }
  async function loadMemories(event) {
    event?.preventDefault();
    if (memoryKey.length < 32 || memoryKey.length > 128) {
      setNotice("Memory key must be 32–128 characters. It is separate from the API bearer token.");
      return;
    }
    try {
      const query = memoryQuery.trim() ? "?query=" + encodeURIComponent(memoryQuery.trim()) : "";
      const result = await api("/memory" + query, { headers: { "X-JARVIS-Memory-Key": memoryKey } });
      setMemories(result.items || []);
      setMemoryUnlocked(true);
      setNotice("");
    } catch (error) { setNotice(error.message); }
  }
  async function createMemory(event) {
    event.preventDefault();
    try {
      await api("/memory", { method: "POST", headers: { "X-JARVIS-Memory-Key": memoryKey }, body: JSON.stringify({ title: memoryTitle, content: memoryContent, kind: memoryKind }) });
      setMemoryTitle(""); setMemoryContent("");
      await loadMemories();
    } catch (error) { setNotice(error.message); }
  }
  async function removeMemory(id) {
    try {
      await api("/memory/" + id, { method: "DELETE", headers: { "X-JARVIS-Memory-Key": memoryKey } });
      setMemories(items => items.filter(item => item.memory_id !== id));
    } catch (error) { setNotice(error.message); }
  }

  function ensureAudioContext() {
    const AudioContextClass = window.AudioContext || window.webkitAudioContext;
    if (!AudioContextClass) throw new Error("Web Audio is not available in this desktop runtime.");
    const runtime = audioRuntime.current;
    if (!runtime.context) {
      runtime.context = new AudioContextClass();
      runtime.master = runtime.context.createGain();
      runtime.master.gain.value = 0.22 * (audioVolume / 100);
      runtime.master.connect(runtime.context.destination);
    }
    return runtime.context;
  }

  async function playCue(kind = "ready") {
    try {
      const context = ensureAudioContext();
      if (context.state === "suspended") await context.resume();
      const frequencies = { listen: [660, 880], ready: [523.25, 783.99], error: [330, 246.94], stop: [440] };
      const notes = frequencies[kind] || frequencies.ready;
      notes.forEach((frequency, index) => {
        const oscillator = context.createOscillator();
        const gain = context.createGain();
        const start = context.currentTime + index * 0.075;
        oscillator.type = "sine";
        oscillator.frequency.setValueAtTime(frequency, start);
        gain.gain.setValueAtTime(0.0001, start);
        gain.gain.exponentialRampToValueAtTime(0.10, start + 0.012);
        gain.gain.exponentialRampToValueAtTime(0.0001, start + 0.18);
        oscillator.connect(gain);
        gain.connect(audioRuntime.current.master);
        oscillator.start(start);
        oscillator.stop(start + 0.19);
      });
    } catch (error) {
      setVoiceStatus(error.message);
    }
  }

  function stopAmbient() {
    const runtime = audioRuntime.current;
    runtime.ambience.forEach(node => {
      try { node.stop(); } catch {}
      try { node.disconnect(); } catch {}
    });
    runtime.ambience = [];
  }

  async function toggleAmbient(enabled) {
    setAmbientEnabled(enabled);
    if (!enabled) {
      stopAmbient();
      await playCue("stop");
      return;
    }
    try {
      const context = ensureAudioContext();
      if (context.state === "suspended") await context.resume();
      stopAmbient();
      // Original, low-volume synthesized ambient chord; no external music files.
      [110.0, 164.81, 220.0].forEach((frequency, index) => {
        const oscillator = context.createOscillator();
        const gain = context.createGain();
        oscillator.type = "sine";
        oscillator.frequency.value = frequency;
        gain.gain.value = [0.10, 0.07, 0.05][index];
        oscillator.connect(gain);
        gain.connect(audioRuntime.current.master);
        oscillator.start();
        audioRuntime.current.ambience.push(oscillator, gain);
      });
      setVoiceStatus("Original ambient sound is playing. Toggle it off at any time.");
      await playCue("listen");
    } catch (error) {
      setAmbientEnabled(false);
      localStorage.setItem("orion.ambient", "false");
      setNotice(error.message);
    }
  }

  function updateAudioVolume(value) {
    const next = Number(value);
    setAudioVolume(next);
    localStorage.setItem("orion.audioVolume", String(next));
    if (audioRuntime.current.master && audioRuntime.current.context) {
      audioRuntime.current.master.gain.setTargetAtTime(0.22 * next / 100, audioRuntime.current.context.currentTime, 0.04);
    }
  }

  function speakReply(content, sourceText = "", force = false) {
    if ((!voiceRepliesEnabled && !force) || !content) return;
    if (!("speechSynthesis" in window) || !("SpeechSynthesisUtterance" in window)) {
      setVoiceStatus("This Windows/browser runtime does not provide text-to-speech.");
      return;
    }
    const utterance = new SpeechSynthesisUtterance(String(content).slice(0, 2200));
    const mood = speechMood(sourceText);
    utterance.pitch = mood.pitch;
    utterance.rate = mood.rate;
    const voices = window.speechSynthesis.getVoices();
    const preferred = voices.find(v => /^en(-|_)?US$/i.test(v.lang)) || voices.find(v => /^en/i.test(v.lang));
    if (preferred) utterance.voice = preferred;
    utterance.onstart = () => setVoiceStatus("Speaking with the installed system voice.");
    utterance.onend = () => setVoiceStatus("Voice output ready.");
    utterance.onerror = () => setVoiceStatus("System voice could not speak this reply.");
    window.speechSynthesis.cancel();
    window.speechSynthesis.speak(utterance);
  }

  function startVoiceInput() {
    if (!window.confirm("Voice input uses the installed browser/Windows speech-recognition service. Depending on that service, audio may be processed outside this app. Continue?")) return;
    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!Recognition) {
      setVoiceStatus("Speech recognition is unavailable in this runtime. TinyASR offline integration is still pending.");
      setNotice("This build does not yet include TinyASR offline speech recognition.");
      return;
    }
    try {
      recognitionRef.current?.abort();
      const recognition = new Recognition();
      recognition.lang = speechLanguage;
      recognition.interimResults = false;
      recognition.maxAlternatives = 1;
      recognition.onstart = () => {
        setVoiceStatus("Listening through the installed browser/OS speech service. Audio handling follows that service's privacy policy.");
        playCue("listen");
      };
      recognition.onresult = event => {
        const transcript = event.results?.[0]?.[0]?.transcript || "";
        if (transcript) {
          setPrompt(current => [current, transcript].filter(Boolean).join(" ").trim());
          setVoiceStatus("Transcript received. Review it before sending.");
          playCue("ready");
        }
      };
      recognition.onerror = event => {
        setVoiceStatus("Speech recognition error: " + (event.error || "unknown"));
        playCue("error");
      };
      recognition.onend = () => { recognitionRef.current = null; };
      recognitionRef.current = recognition;
      recognition.start();
    } catch (error) {
      setVoiceStatus("Could not start speech recognition: " + error.message);
    }
  }

  useEffect(() => {
    localStorage.setItem("orion.voiceReplies", String(voiceRepliesEnabled));
  }, [voiceRepliesEnabled]);
  useEffect(() => {
    localStorage.setItem("orion.speechLanguage", speechLanguage);
  }, [speechLanguage]);
  useEffect(() => () => {
    recognitionRef.current?.abort();
    window.speechSynthesis?.cancel();
    stopAmbient();
    audioRuntime.current.context?.close();
  }, []);

  function saveSettings() {
    localStorage.setItem("orion.apiBase", apiBase.trim().replace(/\/$/, ""));
    setNotice("Backend address saved on this PC.");
    refresh();
  }

  return <div className="app-shell">
    <aside className="sidebar glass">
      <div className="brand"><IconOrb small /><div><b>ORION</b><span>INTELLIGENCE SYSTEM</span></div></div>
      <div className="side-label">COMMAND</div>
      <nav>{NAV.map(([id, icon, label]) => <button key={id} className={page === id ? "nav-item selected" : "nav-item"} onClick={() => setPage(id)}><span>{icon}</span>{label}{id === "agents" && agents.length > 0 && <em>{agents.length}</em>}</button>)}</nav>
      <div className="sidebar-bottom">
        <div className="connection-mini"><span className={status === "online" ? "pulse online" : "pulse"} /> <div><b>{status === "online" ? "Backend linked" : status === "checking" ? "Connecting…" : "Backend offline"}</b><small>JARVIS CORE · LOCAL</small></div></div>
        <button className="profile"><div className="avatar">O</div><div><b>Operator</b><small>Private workspace</small></div><span>⌄</span></button>
      </div>
    </aside>

    <main className="main-area">
      <header className="topbar"><div className="crumb">ORION <span>/</span> {NAV.find(n => n[0] === page)?.[2].toUpperCase()}</div>
        <div className="top-actions"><span className="clock-label">PRIVATE SESSION</span><span className={status === "online" ? "status-chip good" : "status-chip"}><i />{status === "online" ? "SYSTEM ONLINE" : status.toUpperCase()}</span><button className="icon-btn" onClick={refresh} title="Refresh status">↻</button></div>
      </header>

      {notice && <div className="notice"><span>{notice}</span><button onClick={() => setNotice("")}>×</button></div>}

      {page === "overview" && <div className="page-content">
        <div className="welcome-row"><div><span className="eyebrow">PERSONAL INTELLIGENCE · COMMAND DECK</span><h1>Good to see you, <span>Operator.</span></h1><p>Your private intelligence workspace is ready when you are.</p></div><div className="date-pill">◷ &nbsp;{new Date().toLocaleDateString(undefined,{weekday:"long",month:"long",day:"numeric"})}</div></div>
        <div className="hero glass"><div className="hero-copy"><span className="eyebrow">ORION CORE · NEURAL INTERFACE</span><h2>Think beyond<br/><span>the ordinary.</span></h2><p>One command center. Your agents, tools, memory and intelligence—connected.</p><button className="primary-btn" onClick={() => setPage("chat")}>Open neural chat <span>↗</span></button></div><div className="hero-orb"><div className="orb-rings"><span/><span/><span/></div><IconOrb/><div className="orb-caption">O R I O N <small>CORE ACTIVE</small></div></div><div className="hero-grid"/></div>
        <div className="stats-grid"><Stat label="AGENT NETWORK" value={agents.length.toString().padStart(2,"0")} detail={`${activeAgents} active · ${agents.length-activeAgents} idle`}/><Stat label="SKILL MATRIX" value={skills.length.toString().padStart(2,"0")} detail={`${enabledSkills} enabled capabilities`}/><Stat label="TASK ACTIVITY" value={tasks.length.toString().padStart(2,"0")} detail="Recent backend tasks"/><Stat label="MODEL PROVIDERS" value={models.length.toString().padStart(2,"0")} detail="Configured by backend"/></div>
        <div className="dashboard-grid"><Panel title="Agent network" eyebrow="LIVE OPERATIONS" action={<button className="text-btn" onClick={() => setPage("agents")}>View all ↗</button>}>
          {agents.length ? agents.slice(0,4).map(a => <div className="list-row" key={a.id}><div className="item-icon">✧</div><div className="item-main"><b>{a.name}</b><small>{a.task_type || "Specialist agent"}</small></div><span className={a.status === "active" ? "tag active" : "tag"}>{a.status}</span></div>) : <Empty text="No agents loaded yet. Connect your backend to see your agent network."/>}
        </Panel><Panel title="System telemetry" eyebrow="CONNECTION STATUS">
          <div className="telemetry"><div className="telemetry-orb"><IconOrb small/></div><div><b>{status === "online" ? "All systems responding" : "Awaiting backend connection"}</b><small>{health?.status === "ok" ? "JARVIS API health check passed" : "Start the local backend to activate live data."}</small></div></div>
          <div className="metric-line"><span>API endpoint</span><b>{apiBase.replace("http://","")}</b></div><div className="metric-line"><span>Last sync</span><b>{lastSync}</b></div><div className="metric-line"><span>Privacy mode</span><b>LOCAL FIRST</b></div>
        </Panel></div>
      </div>}

      {page === "chat" && <div className="chat-page"><div className="chat-heading"><div><span className="eyebrow">DIRECT NEURAL LINK</span><h1>Neural <span>Chat</span></h1><p>Talk to your configured model through the existing JARVIS API.</p></div><label className="privacy-select">ROUTING <select value={privacy} onChange={e=>setPrivacy(e.target.value)}><option value="local_only">Local only</option><option value="allow_cloud">Allow cloud</option></select></label></div>
        <div className="glass chat-window"><div className="chat-top"><div className="chat-identity"><IconOrb small/><div><b>ORION ASSISTANT</b><small>{status === "online" ? "Connected to JARVIS API" : "Backend not connected"}</small></div></div><span className="tag active">PRIVATE SESSION</span></div>
          <div className="messages">{messages.map((m,i)=><div className={m.role === "user" ? "message user-message" : "message assistant-message"} key={i}><div className="message-avatar">{m.role === "user" ? "U" : "O"}</div><div className="message-body"><div className="message-label">{m.role === "user" ? "YOU" : "ORION"} {m.meta && <small>{m.meta}</small>}</div><p className={m.error ? "error-text" : ""}>{m.content}</p></div></div>)}{busy && <div className="typing"><span/><span/><span/> ORION is thinking…</div>}<div ref={chatEnd}/></div>
          <form className="composer" onSubmit={sendMessage}><textarea value={prompt} onChange={e=>setPrompt(e.target.value)} placeholder="Message ORION… (Enter to send, Shift + Enter for new line)" onKeyDown={e=>{if(e.key==="Enter"&&!e.shiftKey){e.preventDefault();sendMessage(e);}}}/><button type="button" className="send-btn voice-input-btn" onClick={startVoiceInput} title="Use installed speech recognition">🎙</button><button className="send-btn" disabled={busy || !prompt.trim()}>↑</button></form><div className="composer-foot"><span>⌁ &nbsp;Bounded API access · no unrestricted device actions</span><span>{privacy === "local_only" ? "LOCAL ROUTING" : "CLOUD CONSENT ENABLED"}</span></div><div className="voice-status">{voiceStatus}</div>
        </div></div>}

      {page === "agents" && <div className="page-content"><div className="section-heading"><div><span className="eyebrow">MULTI-AGENT ORCHESTRATION</span><h1>Agent <span>Network</span></h1><p>Manage the specialist agents stored in your existing backend.</p></div><button className="outline-btn" onClick={refresh}>↻ Refresh network</button></div><div className="cards-grid">{agents.map(a=><div className="glass agent-card" key={a.id}><div className="card-symbol">✧</div><span className={a.status==="active"?"tag active":"tag"}>{a.status}</span><h3>{a.name}</h3><p>{a.description || "Specialist intelligence agent."}</p><div className="card-meta">{a.task_type || "general"} · {a.id.slice(0,8)}</div><button className="outline-btn full" onClick={()=>toggleAgent(a)}>{a.status==="active"?"Pause agent":"Activate agent"}</button></div>)}</div>{!agents.length&&<Empty text="No saved agents found. The desktop UI reads the same agent registry as your existing project."/>}</div>}

      {page === "skills" && <div className="page-content"><div className="section-heading"><div><span className="eyebrow">CAPABILITY REGISTRY</span><h1>Skill <span>Matrix</span></h1><p>Inspect and enable existing skill manifests. Unapproved handlers remain non-executable.</p></div><button className="outline-btn" onClick={refresh}>↻ Refresh</button></div><div className="glass table-panel"><div className="table-head"><span>SKILL</span><span>RUNTIME HANDLER</span><span>STATUS</span><span>ACTION</span></div>{skills.map(s=><div className="table-row" key={s.skill_id}><div><b>{s.name}</b><small>{s.description || s.skill_id}</small></div><span>{s.runtime_tool_id || "No approved handler"}</span><span className={s.enabled?"tag active":"tag"}>{s.enabled?"Enabled":"Disabled"}</span><button className="text-btn" onClick={()=>toggleSkill(s)}>{s.enabled?"Disable":"Enable"}</button></div>)}{!skills.length&&<Empty text="No skills are currently registered in the backend."/>}</div></div>}

      {page === "tasks" && <div className="page-content"><div className="section-heading"><div><span className="eyebrow">EXECUTION HISTORY</span><h1>Task <span>Center</span></h1><p>Recent tasks reported by the JARVIS task runtime.</p></div><button className="outline-btn" onClick={refresh}>↻ Refresh</button></div><div className="glass table-panel"><div className="table-head task-head"><span>TASK</span><span>TOOL</span><span>STATUS</span><span>CREATED</span></div>{tasks.map(t=><div className="table-row task-row" key={t.task_id}><div><b>{(t.result ? JSON.stringify(t.result).slice(0,72) : t.task_id)}</b><small>{t.task_id}</small></div><span>{t.tool_id}</span><span className="tag">{t.status}</span><span>{t.created_at || "—"}</span></div>)}{!tasks.length&&<Empty text="No task activity to display."/>}</div></div>}

      {page === "memory" && <div className="page-content"><div className="section-heading"><div><span className="eyebrow">PRIVATE KNOWLEDGE VAULT</span><h1>ORION <span>Memory</span></h1><p>Access the same private memory store using its separate memory key.</p></div></div>
        <Panel title="Unlock memory vault" eyebrow="PRIVATE KEY REQUIRED"><label className="field-label">X-JARVIS-MEMORY-KEY</label><input className="field" type="password" value={memoryKey} onChange={e=>setMemoryKey(e.target.value)} placeholder="Enter your existing 32–128 character memory key"/><div className="settings-actions"><button className="primary-btn" onClick={loadMemories}>Unlock & load memories ↗</button><button className="outline-btn" onClick={()=>{setMemoryKey("");setMemories([]);setMemoryUnlocked(false);}}>Lock vault</button></div><p className="muted-copy">The key is held only in this page's memory. It is not saved to local storage or source code, and is sent only to your configured JARVIS API.</p></Panel>
        {memoryUnlocked && <><Panel title="Create memory" eyebrow="SAVE TO PRIVATE VAULT"><form onSubmit={createMemory}><label className="field-label">TITLE</label><input className="field" value={memoryTitle} onChange={e=>setMemoryTitle(e.target.value)} required maxLength="160" placeholder="Memory title"/><label className="field-label">TYPE</label><select className="field" value={memoryKind} onChange={e=>setMemoryKind(e.target.value)}><option value="note">Note</option><option value="fact">Fact</option><option value="preference">Preference</option><option value="project">Project</option><option value="decision">Decision</option></select><label className="field-label">CONTENT</label><textarea className="field" value={memoryContent} onChange={e=>setMemoryContent(e.target.value)} required maxLength="8000" rows="4" placeholder="Write a private memory…"/><div className="settings-actions"><button className="primary-btn" disabled={!memoryTitle.trim()||!memoryContent.trim()}>Save memory</button></div></form></Panel><Panel title={"Saved memories · " + memories.length} eyebrow="YOUR KNOWLEDGE"><input className="field" value={memoryQuery} onChange={e=>setMemoryQuery(e.target.value)} placeholder="Search saved memories"/><div className="settings-actions"><button className="outline-btn" onClick={loadMemories}>Search vault</button></div>{memories.map(m=><div className="memory-item" key={m.memory_id}><div><b>{m.title}</b><span className="tag">{m.kind}</span><p>{m.content}</p><small>{m.updated_at}</small></div><button className="text-btn" onClick={()=>removeMemory(m.memory_id)}>Delete</button></div>)}</Panel></>}
      </div>}
      {page === "settings" && <div className="page-content"><div className="section-heading"><div><span className="eyebrow">SYSTEM CONFIGURATION</span><h1>System <span>Settings</span></h1><p>Connect the desktop interface to your local JARVIS backend.</p></div></div><Panel title="Backend connection" eyebrow="LOCAL API CONFIGURATION"><label className="field-label">API BASE URL</label><input className="field" value={apiBase} onChange={e=>setApiBase(e.target.value)} placeholder="http://127.0.0.1:8000/api/v1"/><label className="field-label">BEARER TOKEN <span>(OPTIONAL FOR LOOPBACK DEVELOPMENT)</span></label><input className="field" type="password" value={token} onChange={e=>setToken(e.target.value)} placeholder="Enter token for protected API access"/><p className="muted-copy">The token stays in memory for this browser session and is never written to source files. The API URL is saved locally on this PC.</p><div className="settings-actions"><button className="primary-btn" onClick={saveSettings}>Save & connect ↗</button><button className="outline-btn" onClick={refresh}>Test connection</button></div></Panel><Panel title="Voice, sound & ambience" eyebrow="OPTIONAL AUDIO CONTROLS">
          <div className="audio-settings">
            <label><input type="checkbox" checked={voiceRepliesEnabled} onChange={e=>setVoiceRepliesEnabled(e.target.checked)} /> Speak assistant replies using the installed Windows voice</label>
            <label><input type="checkbox" checked={ambientEnabled} onChange={e=>toggleAmbient(e.target.checked)} /> Enable original synthesized ambient sound</label>
            <label className="field-label">VOICE INPUT LANGUAGE</label>
            <select className="field" value={speechLanguage} onChange={e=>setSpeechLanguage(e.target.value)}>
              <option value="en-US">English (United States)</option>
              <option value="ur-PK">Urdu (Pakistan)</option>
            </select>
            <label className="field-label">SOUND VOLUME · {audioVolume}%</label>
            <input className="audio-slider" type="range" min="0" max="100" value={audioVolume} onChange={e=>updateAudioVolume(e.target.value)} />
            <div className="settings-actions">
              <button className="outline-btn" onClick={()=>playCue("ready")}>Preview sound cue</button>
              <button className="outline-btn" onClick={()=>speakReply("ORION AI voice system online. How may I assist you?", "neutral", true)}>Preview voice</button>
              <button className="outline-btn" onClick={()=>{window.speechSynthesis?.cancel();setVoiceStatus("Speech stopped.");playCue("stop");}}>Stop voice</button>
            </div>
            <p className="muted-copy">Voice uses the Windows/browser speech service; the available voice, language and offline capability depend on your installed speech engine. The microphone button uses that same installed recognition service and may process audio according to its privacy policy. TinyASR offline recognition and a bundled cinematic voice are not included yet. Ambient sound is generated by ORION, is optional, and is off by default.</p>
          </div>
        </Panel>
        <Panel title="Provider availability" eyebrow="MODEL ROUTER"><div className="provider-list">{models.map(m=><div className="list-row" key={m.provider+m.model_id}><div className="item-icon">◈</div><div className="item-main"><b>{m.provider}</b><small>{m.model_id}</small></div><span className="tag active">{m.kind}</span></div>)}{!models.length&&<Empty text="No providers reported as configured by the backend."/>}</div></Panel></div>}
      <footer className="footer"><span>ORION AI <i>·</i> OPERATIONAL REASONING & INTELLIGENT ORCHESTRATION NETWORK</span><span>PRIVATE BY DESIGN · {new Date().getFullYear()}</span></footer>
    </main>
  </div>;
}
function Empty({text}) { return <div className="empty-state"><span>◇</span><p>{text}</p></div>; }

export default App;
