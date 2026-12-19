"""Deterministic, text-only emotion estimation for JARVIS replies.

This module estimates the *likely mood* of a user's message from words in
English and Roman Urdu, then suggests a reply tone. It is a simple,
transparent keyword model: it is not consciousness, it does not listen to
voice prosody, and it never makes decisions on its own. Later phases may
add voice-based affect detection behind an explicit user setting.
"""

from dataclasses import dataclass
from typing import Literal

EmotionLabel = Literal[
    "neutral",
    "happy",
    "excited",
    "calm",
    "focused",
    "grateful",
    "concerned",
    "sad",
    "angry",
    "tired",
]

# keyword -> (label, valence delta, arousal delta, weight)
_KEYWORDS: dict[str, tuple[EmotionLabel, float, float, float]] = {
    # happy / excited
    "happy": ("happy", 0.6, 0.2, 1.0),
    "khush": ("happy", 0.6, 0.2, 1.0),
    "great": ("happy", 0.5, 0.2, 0.8),
    "awesome": ("excited", 0.7, 0.5, 1.0),
    "zabardast": ("excited", 0.7, 0.5, 1.0),
    "kamaal": ("excited", 0.6, 0.4, 0.9),
    "excited": ("excited", 0.6, 0.6, 1.0),
    "yay": ("excited", 0.6, 0.6, 0.9),
    "maza": ("happy", 0.5, 0.3, 0.8),
    "mazay": ("happy", 0.5, 0.3, 0.8),
    "love": ("happy", 0.5, 0.3, 0.7),
    # grateful
    "thank": ("grateful", 0.5, 0.0, 0.9),
    "thanks": ("grateful", 0.5, 0.0, 0.9),
    "shukriya": ("grateful", 0.5, 0.0, 1.0),
    "shukria": ("grateful", 0.5, 0.0, 1.0),
    "mehrbani": ("grateful", 0.5, 0.0, 0.9),
    # calm
    "calm": ("calm", 0.3, -0.3, 0.9),
    "relax": ("calm", 0.3, -0.3, 0.8),
    "sukoon": ("calm", 0.4, -0.3, 1.0),
    "theek": ("calm", 0.2, -0.1, 0.4),
    # focused / urgent work mode
    "focus": ("focused", 0.0, 0.3, 0.8),
    "jaldi": ("focused", -0.1, 0.5, 0.8),
    "urgent": ("focused", -0.1, 0.5, 0.9),
    "serious": ("focused", 0.0, 0.2, 0.7),
    # concerned / worried
    "worried": ("concerned", -0.5, 0.4, 1.0),
    "pareshan": ("concerned", -0.5, 0.4, 1.0),
    "tension": ("concerned", -0.5, 0.5, 1.0),
    "mushkil": ("concerned", -0.4, 0.3, 0.9),
    "problem": ("concerned", -0.4, 0.3, 0.8),
    "afraid": ("concerned", -0.5, 0.5, 0.9),
    "dar": ("concerned", -0.4, 0.4, 0.7),
    # sad
    "sad": ("sad", -0.6, -0.3, 1.0),
    "upset": ("sad", -0.5, -0.1, 0.9),
    "dukh": ("sad", -0.6, -0.2, 1.0),
    "akela": ("sad", -0.5, -0.3, 0.9),
    "lonely": ("sad", -0.5, -0.3, 0.9),
    # angry / frustrated
    "angry": ("angry", -0.6, 0.6, 1.0),
    "gussa": ("angry", -0.6, 0.6, 1.0),
    "frustrated": ("angry", -0.5, 0.5, 1.0),
    "tang": ("angry", -0.4, 0.4, 0.7),
    "hate": ("angry", -0.5, 0.4, 0.8),
    # tired
    "tired": ("tired", -0.3, -0.5, 1.0),
    "thaka": ("tired", -0.3, -0.5, 1.0),
    "thak": ("tired", -0.3, -0.5, 0.9),
    "neend": ("tired", -0.2, -0.5, 0.9),
    "sleepy": ("tired", -0.3, -0.5, 0.9),
}

_NEGATIONS = {"not", "no", "never", "nahi", "na", "mat"}

_TONE_BY_LABEL: dict[EmotionLabel, str] = {
    "neutral": "Reply naturally and helpfully, in the user's language.",
    "happy": "User sounds happy; reply warmly and match their positive energy.",
    "excited": "User sounds excited; reply energetically but stay accurate.",
    "calm": "User sounds calm; reply gently and concisely.",
    "focused": "User sounds focused or in a hurry; reply briefly and directly.",
    "grateful": "User is thankful; acknowledge politely and offer next help.",
    "concerned": "User sounds worried; reply reassuringly, simply, step by step.",
    "sad": "User sounds sad; reply empathetically, do not rush or joke.",
    "angry": "User sounds frustrated; stay calm, apologize briefly, fix the issue.",
    "tired": "User sounds tired; keep the reply short and easy.",
}


@dataclass(frozen=True)
class EmotionState:
    """Estimated mood of one user message."""

    label: EmotionLabel
    valence: float  # -1 (very negative) .. 1 (very positive)
    arousal: float  # 0 (very calm/sleepy) .. 1 (very activated)
    confidence: float  # 0 .. 1, based on matched keyword weight


def _clamp(value: float, low: float, high: float) -> float:
    return max(low, min(high, value))


def detect_emotion(text: str) -> EmotionState:
    """Estimate emotion from English/Roman-Urdu keywords; defaults to neutral."""
    words = [w.strip(".,!?;:\"'()[]") for w in text.lower().split()]
    valence = 0.0
    arousal = 0.3
    total_weight = 0.0
    label_scores: dict[EmotionLabel, float] = {}

    for index, word in enumerate(words):
        entry = _KEYWORDS.get(word)
        if entry is None:
            continue
        label, v_delta, a_delta, weight = entry
        negated = any(w in _NEGATIONS for w in words[max(0, index - 2) : index])
        if negated:
            v_delta = -v_delta
            if label in {"happy", "excited", "grateful", "calm"}:
                label = "concerned" if v_delta < 0 else label
        valence += v_delta * weight
        arousal += a_delta * weight
        total_weight += weight
        label_scores[label] = label_scores.get(label, 0.0) + weight

    if total_weight == 0.0 or not label_scores:
        return EmotionState(label="neutral", valence=0.0, arousal=0.3, confidence=0.0)

    valence = _clamp(valence / max(1.0, total_weight), -1.0, 1.0)
    arousal = _clamp(0.3 + (arousal - 0.3) / max(1.0, total_weight), 0.0, 1.0)
    label = max(label_scores, key=label_scores.get)
    confidence = _clamp(total_weight / 2.0, 0.0, 1.0)
    return EmotionState(label=label, valence=valence, arousal=arousal, confidence=confidence)


def tone_instruction(state: EmotionState) -> str:
    """Short prompt-ready tone hint for the central brain (Phase 2 wiring)."""
    return _TONE_BY_LABEL.get(state.label, _TONE_BY_LABEL["neutral"])


class EmpathyEngine:
    """Short-term mood tracker with gentle smoothing across messages.

    One excited message should not make JARVIS hyper for the whole chat, and
    one sad message should not stick forever: valence/arousal blend with the
    recent mood, then decay back toward neutral on every observation.
    """

    def __init__(self) -> None:
        self._valence = 0.0
        self._arousal = 0.3
        self._last_label: EmotionLabel = "neutral"

    def reset(self) -> None:
        self._valence = 0.0
        self._arousal = 0.3
        self._last_label = "neutral"

    def observe(self, text: str) -> EmotionState:
        """Update the tracked mood from one message and return the state."""
        detected = detect_emotion(text)
        if detected.confidence == 0.0:
            # Decay gently toward neutral instead of snapping back instantly.
            self._valence *= 0.7
            self._arousal += (0.3 - self._arousal) * 0.3
            return EmotionState(
                label=self._last_label if abs(self._valence) > 0.15 else "neutral",
                valence=self._valence,
                arousal=self._arousal,
                confidence=0.0,
            )
        self._valence = _clamp(0.5 * self._valence + 0.5 * detected.valence, -1.0, 1.0)
        self._arousal = _clamp(0.5 * self._arousal + 0.5 * detected.arousal, 0.0, 1.0)
        self._last_label = detected.label
        return EmotionState(
            label=detected.label,
            valence=self._valence,
            arousal=self._arousal,
            confidence=detected.confidence,
        )

    def tone(self, text: str) -> tuple[EmotionState, str]:
        """Convenience: observe one message and return (state, tone hint)."""
        state = self.observe(text)
        return state, tone_instruction(state)
