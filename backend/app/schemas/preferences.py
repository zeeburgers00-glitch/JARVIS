from typing import Literal

from pydantic import BaseModel, Field

VoiceGender = Literal["male", "female", "neutral"]
EmotionStyle = Literal[
    "natural", "friendly", "empathetic", "calm",
    "confident", "playful", "professional",
]


class AssistantPreferences(BaseModel):
    voice_gender: VoiceGender = "female"
    voice_id: str = Field(default="default", min_length=1, max_length=80)
    emotion_style: EmotionStyle = "natural"
    response_warmth: int = Field(default=70, ge=0, le=100)
    use_natural_emotion: bool = True
