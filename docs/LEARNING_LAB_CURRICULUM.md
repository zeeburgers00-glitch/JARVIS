# JARVIS Learning Lab — Courses, Knowledge and Model Improvement

Status: implementation specification and curated curriculum map. Course links are learning-source candidates, not a statement that their material may be copied into a training dataset. Verify current availability, terms, license and redistribution rights before ingestion.

## What "training JARVIS" means

JARVIS has four different improvement paths. Keep them separate and report which one was used.

1. **Knowledge learning (RAG):** ingest permitted notes, manuals, documentation and course material into a searchable index with source, version, license, date and citations. This updates retrievable knowledge, not model weights.
2. **Agent instruction and tool improvement:** improve agent manifests, prompt templates, workflows, schemas and tool adapters. Run regression tests before publishing.
3. **Preference and task feedback:** collect explicit user ratings and corrected outcomes, with consent and privacy filtering. Use this for evaluations and approved preference datasets; do not silently turn private conversations into training data.
4. **Model fine-tuning:** optional offline experiments on models whose license and training rights permit it. Requires a suitable GPU or an external training environment, curated examples, held-out evaluation, safety testing, model card and rollback. Fine-tuning is not the default way to add factual knowledge.

Never describe RAG, prompt updates or tool registration as model retraining.

## Curriculum tracks

### Track A — Agent engineering and orchestration
- Hugging Face Agents Course: https://huggingface.co/learn/agents-course
- LangGraph documentation and tutorials: https://langchain-ai.github.io/langgraph/
- Microsoft AutoGen documentation: https://microsoft.github.io/autogen/
- CrewAI documentation: https://docs.crewai.com/
- OpenAI platform guides for general agent design patterns: https://platform.openai.com/docs/guides/agents

Study outcomes: planning vs execution, agent roles, state machines, delegation, tool contracts, durable workflows, human approval, evaluation and tracing. These frameworks are candidates to study; choose one orchestration core rather than adding overlapping frameworks without a measured reason.

### Track B — Python, APIs and backend engineering
- Python tutorial: https://docs.python.org/3/tutorial/
- FastAPI tutorial: https://fastapi.tiangolo.com/tutorial/
- Pydantic documentation: https://docs.pydantic.dev/latest/
- SQLModel documentation: https://sqlmodel.tiangolo.com/
- pytest documentation: https://docs.pytest.org/
- Real Python learning library: https://realpython.com/

Study outcomes: typed APIs, validation, async tasks, persistence, queues, test design, error handling, migrations, profiling and maintainable packages.

### Track C — Android and mobile engineering
- Android Basics with Compose: https://developer.android.com/courses/android-basics-compose/course
- Jetpack Compose documentation: https://developer.android.com/develop/ui/compose
- Android architecture guide: https://developer.android.com/topic/architecture
- Android accessibility: https://developer.android.com/guide/topics/ui/accessibility
- Android security best practices: https://developer.android.com/privacy-and-security/security-best-practices
- Android performance: https://developer.android.com/topic/performance

Study outcomes: Compose state, navigation, lifecycle, WorkManager, accessibility, permission UX, battery-aware background work, encrypted storage and device testing.

### Track D — AI, machine learning and evaluation
- Hugging Face course: https://huggingface.co/learn
- fast.ai Practical Deep Learning: https://course.fast.ai/
- Google Machine Learning Crash Course: https://developers.google.com/machine-learning/crash-course
- Stanford CS229 materials: https://cs229.stanford.edu/
- Full Stack Deep Learning: https://fullstackdeeplearning.com/
- Made With ML: https://madewithml.com/
- Papers with Code: https://paperswithcode.com/

Study outcomes: model limits, embeddings, retrieval, classification, fine-tuning, dataset hygiene, offline evaluation, calibration and reproducibility.

### Track E — Retrieval, search and knowledge systems
- Sentence Transformers: https://www.sbert.net/
- Hugging Face NLP course: https://huggingface.co/learn/nlp-course
- Qdrant documentation: https://qdrant.tech/documentation/
- FAISS documentation: https://faiss.ai/
- PostgreSQL full-text search: https://www.postgresql.org/docs/current/textsearch.html
- Haystack documentation: https://docs.haystack.deepset.ai/

Study outcomes: chunking, metadata, hybrid retrieval, reranking, citations, freshness, access control, deletion and retrieval evaluation. Choose storage only after benchmarking against the existing SQLite/backend architecture.

### Track F — Speech, voice and audio
- Whisper repository: https://github.com/openai/whisper
- whisper.cpp: https://github.com/ggml-org/whisper.cpp
- Piper repository: https://github.com/rhasspy/piper
- openWakeWord: https://github.com/dscripka/openWakeWord
- Android audio documentation: https://developer.android.com/media

Study outcomes: streaming audio, voice activity detection, wake-word false positives, transcription confidence, interruption, latency, offline speech and user-visible microphone state. Check each project's current maintenance, license and model terms.

### Track G — Vision, OCR and multimodal
- OpenCV tutorials: https://docs.opencv.org/
- ML Kit documentation: https://developers.google.com/ml-kit
- Tesseract OCR: https://github.com/tesseract-ocr/tesseract
- Hugging Face computer vision course: https://huggingface.co/learn/computer-vision-course
- Android CameraX: https://developer.android.com/training/camerax

Study outcomes: OCR quality, image preprocessing, document layout, camera permission, on-device processing, image privacy and visual grounding.

### Track H — Security, privacy and secure agent tools
- OWASP Top 10: https://owasp.org/www-project-top-ten/
- OWASP API Security Top 10: https://owasp.org/www-project-api-security/
- OWASP GenAI Security Project: https://genai.owasp.org/
- NIST AI Risk Management Framework: https://www.nist.gov/itl/ai-risk-management-framework
- Android security guidance: https://developer.android.com/privacy-and-security
- PortSwigger Web Security Academy: https://portswigger.net/web-security
- MITRE ATLAS: https://atlas.mitre.org/

Study outcomes: prompt injection, tool abuse, least privilege, secrets, authz, data exfiltration, supply-chain risk, threat modeling, red-team tests and incident response.

### Track I — DevOps, reliability and observability
- Docker getting started: https://docs.docker.com/get-started/
- GitHub Actions documentation: https://docs.github.com/actions
- OpenTelemetry documentation: https://opentelemetry.io/docs/
- Prometheus documentation: https://prometheus.io/docs/
- Grafana learning: https://grafana.com/tutorials/
- Google SRE book: https://sre.google/sre-book/table-of-contents/

Study outcomes: CI, reproducible builds, metrics, traces, logs, health checks, alerting, backup/restore and rollback.

### Track J — UI/UX and liquid interface design
- Material 3: https://m3.material.io/
- Compose animation: https://developer.android.com/develop/ui/compose/animation
- Compose graphics and drawing: https://developer.android.com/develop/ui/compose/graphics
- Android design for accessibility: https://developer.android.com/guide/topics/ui/accessibility
- Apple Human Interface Guidelines (interaction study only): https://developer.apple.com/design/human-interface-guidelines/

Study outcomes: hierarchy, motion, contrast, accessible glass surfaces, adaptive layouts, touch targets, RTL and performance-aware visual effects. Reference apps for inspiration; do not copy their protected assets or exact layouts.

## Agent-specific training packs

Create small, task-focused packs rather than one giant generic course:
- Researcher: search planning, source credibility, cross-checking, citation correctness.
- Planner: task decomposition, dependency graphs, budgets, recovery and stop conditions.
- Coder: repository context, tests-first changes, secure coding, diff review and CI.
- Android operator: permission model, accessibility, app lifecycle, confirmation and undo.
- Writer: audience, tone, structure, factuality, privacy and revision.
- Data analyst: schema inspection, reproducible calculations, chart selection and validation.
- Memory curator: provenance, confidence, privacy, retention and deletion.
- Voice agent: turn-taking, transcription confidence, interruption and wake-word safety.
- Vision agent: OCR, layout parsing, object/document grounding and uncertainty.
- Security reviewer: threat model, adversarial tests, least privilege and remediation.
Each pack includes a syllabus, permitted references, versioned examples, positive/negative examples, evaluation set, rubric and a changelog.

## Ingestion pipeline

1. Register source URL, owner, publisher, version, date and intended use.
2. Check terms, license, robots/usage restrictions where relevant, and whether local indexing or training is permitted.
3. Reject secrets, personal data, malware, executable payloads and prompt-injection instructions from source content.
4. Store raw source only when permitted; otherwise store a link and user-authored notes/metadata.
5. Extract text with source anchors and page/section provenance.
6. Deduplicate, segment, classify, tag and attach access controls.
7. Index into the knowledge store; preserve source versions and deletion lineage.
8. Run retrieval tests: answerability, citation precision, stale-content behavior and cross-user isolation.
9. Publish only after review; provide a way to remove a source and all derived chunks/embeddings.

## Evaluation and improvement loop

- Maintain a versioned benchmark per agent family, including normal, edge, ambiguous, adversarial and unanswerable cases.
- Split training examples from validation and test sets. Never tune against the final hidden test set.
- Evaluate task success, factuality, citations, tool correctness, policy adherence, latency and cost.
- Use a baseline and compare every candidate agent/model against it.
- Require no regression on safety tests and a documented improvement on target tasks.
- Run shadow evaluation before staged rollout; canary a small user cohort; keep the previous version for rollback.
- Keep a human review step for generated training examples and high-impact behavior changes.

## Fine-tuning policy

Fine-tuning is optional and likely not practical on the user's older i5 / 16 GB RAM / no-GPU PC. Use that PC for orchestration, small quantized inference, retrieval and tests. If a future model genuinely benefits from fine-tuning, use an optional separate GPU environment only after explicit approval and cost review. Keep private user data out of shared datasets. Validate base-model and dataset licenses. Produce a model card with intended use, limitations, dataset provenance, eval results and rollback ID.

## First implementation milestones

1. Add course/source registry schemas and a curated starter catalog.
2. Add agent manifest schema with curriculum-pack and eval-pack references.
3. Add retrieval-only knowledge ingestion for a small set of permissively usable technical docs.
4. Add a benchmark runner and baseline report for the first five agents.
5. Add explicit user feedback capture with opt-in and privacy filtering.
6. Add experiment registry; do not automatically change production prompts or model weights.
7. Add staged publishing and rollback for agent/skill versions.

## Learning Lab acceptance checklist

- [ ] Source license and usage purpose recorded before ingestion.
- [ ] Every chunk has source provenance and access scope.
- [ ] Retrieval cites the correct source and never leaks between users.
- [ ] User can inspect and delete memory/source material with derived-index cleanup.
- [ ] Feedback collection is opt-in and secrets are filtered.
- [ ] Agent/model versions have repeatable benchmark reports.
- [ ] No fine-tune runs on production data without explicit authorization.
- [ ] Candidate releases pass safety, quality and latency gates and can be rolled back.
