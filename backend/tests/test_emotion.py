"""Tests for the deterministic text emotion estimator."""

from app.core.emotion import EmpathyEngine, detect_emotion, tone_instruction


def test_english_happy_message_detected() -> None:
    state = detect_emotion("I am really happy today, this is great!")
    assert state.label == "happy"
    assert state.valence > 0.3
    assert state.confidence > 0.0


def test_roman_urdu_worried_message_detected() -> None:
    state = detect_emotion("Main bohot pareshan hoon, tension ho rahi hai")
    assert state.label == "concerned"
    assert state.valence < 0.0


def test_roman_urdu_grateful_message_detected() -> None:
    state = detect_emotion("Shukriya bhai, bohot mehrbani")
    assert state.label == "grateful"


def test_tired_roman_urdu_message_detected() -> None:
    state = detect_emotion("Main thak gaya hoon, neend aa rahi hai")
    assert state.label == "tired"
    assert state.arousal < 0.3


def test_neutral_message_has_zero_confidence() -> None:
    state = detect_emotion("Kya haal hai, kal ka plan batao")
    assert state.label == "neutral"
    assert state.confidence == 0.0


def test_negation_flips_positive_word() -> None:
    state = detect_emotion("I am not happy at all")
    assert state.valence < 0.0
    assert state.label != "happy"


def test_tone_instruction_matches_label() -> None:
    worried = detect_emotion("Mujhe tension ho rahi hai")
    assert "reassuringly" in tone_instruction(worried)
    tired = detect_emotion("I am tired")
    assert "short" in tone_instruction(tired)


def test_empathy_engine_smooths_mood() -> None:
    engine = EmpathyEngine()
    first = engine.observe("I am angry and frustrated")
    assert first.label == "angry"
    # A calm follow-up should soften, not instantly erase, the mood.
    second = engine.observe("theek hai, relax karo")
    assert second.valence > first.valence


def test_empathy_engine_reset_restores_neutral() -> None:
    engine = EmpathyEngine()
    engine.observe("Main bohot khush hoon, zabardast!")
    engine.reset()
    state = engine.observe("hello")
    assert state.label == "neutral"
    assert state.valence == 0.0
