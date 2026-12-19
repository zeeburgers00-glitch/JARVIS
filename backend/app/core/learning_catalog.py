"""Learning Lab catalog and per-user progress tracking (metadata only).

The catalog links to free public courses. Lesson *titles* are original
summaries written for planning; no course content is copied into this
repository. Completing lessons updates JARVIS *knowledge retrieval and
instructions* (later phases), it does **not** retrain model weights —
fine-tuning is a separate, optional step that does not fit this hardware.
"""

from dataclasses import dataclass, field


@dataclass(frozen=True)
class Lesson:
    lesson_id: str
    title: str
    minutes: int


@dataclass(frozen=True)
class Course:
    course_id: str
    title: str
    category: str
    level: str
    source_url: str
    skills: tuple[str, ...]
    lessons: tuple[Lesson, ...]
    license_note: str = "Check the linked course page for its license; metadata only."


def _lessons(*items: tuple[str, str, int]) -> tuple[Lesson, ...]:
    return tuple(Lesson(lesson_id=i, title=t, minutes=m) for i, t, m in items)


COURSES: tuple[Course, ...] = (
    Course(
        course_id="python-foundations",
        title="Python Foundations",
        category="programming",
        level="beginner",
        source_url="https://docs.python.org/3/tutorial/",
        skills=("python", "debugging", "testing-basics"),
        lessons=_lessons(
            ("py-01", "Variables, types and control flow", 45),
            ("py-02", "Functions and modules", 45),
            ("py-03", "Data structures and comprehensions", 60),
            ("py-04", "Classes and object-oriented basics", 60),
            ("py-05", "Files, errors and virtual environments", 45),
            ("py-06", "Writing your first tests with pytest", 45),
        ),
    ),
    Course(
        course_id="fastapi-backend",
        title="FastAPI Backend Development",
        category="backend",
        level="intermediate",
        source_url="https://github.com/fastapi/fastapi",
        skills=("fastapi", "rest-apis", "pydantic", "auth-basics"),
        lessons=_lessons(
            ("fa-01", "Apps, routers and path operations", 45),
            ("fa-02", "Request/response schemas with Pydantic", 60),
            ("fa-03", "Dependency injection and settings", 45),
            ("fa-04", "Errors, validation and status codes", 45),
            ("fa-05", "Bearer-token authentication patterns", 60),
            ("fa-06", "Testing FastAPI apps with TestClient", 60),
        ),
    ),
    Course(
        course_id="kotlin-android",
        title="Kotlin and Android Development",
        category="android",
        level="beginner",
        source_url="https://github.com/android/architecture-samples",
        skills=("kotlin", "android", "lifecycle", "room-sqlite"),
        lessons=_lessons(
            ("ka-01", "Kotlin basics for Android", 60),
            ("ka-02", "Activities, intents and permissions", 60),
            ("ka-03", "Architecture layers and repositories", 60),
            ("ka-04", "Room and SQLite local storage", 60),
            ("ka-05", "Foreground services and notifications", 45),
            ("ka-06", "Debugging with Logcat", 30),
        ),
    ),
    Course(
        course_id="jetpack-compose",
        title="Jetpack Compose UI",
        category="android",
        level="intermediate",
        source_url="https://github.com/android/architecture-samples",
        skills=("compose", "material3", "state-hoisting", "accessibility"),
        lessons=_lessons(
            ("jc-01", "Composable functions and layout", 60),
            ("jc-02", "State hoisting and unidirectional flow", 60),
            ("jc-03", "Material 3 theming and design tokens", 45),
            ("jc-04", "Lists, navigation and adaptive layouts", 60),
            ("jc-05", "Accessibility and touch targets", 45),
        ),
    ),
    Course(
        course_id="hf-agents-course",
        title="Hugging Face Agents Course",
        category="ai-agents",
        level="beginner",
        source_url="https://github.com/huggingface/agents-course",
        skills=("tool-calling", "agent-loops", "evaluation"),
        lessons=_lessons(
            ("ha-01", "What agents are and when to use them", 40),
            ("ha-02", "Tools and function calling", 60),
            ("ha-03", "Agent frameworks in practice", 60),
            ("ha-04", "Memory and multi-step tasks", 60),
            ("ha-05", "Evaluating and debugging agents", 45),
        ),
    ),
    Course(
        course_id="ms-ai-agents-beginners",
        title="Microsoft AI Agents for Beginners",
        category="ai-agents",
        level="beginner",
        source_url="https://github.com/microsoft/ai-agents-for-beginners",
        skills=("agent-patterns", "rag-basics", "responsible-ai"),
        lessons=_lessons(
            ("ma-01", "AI agent concepts and patterns", 40),
            ("ma-02", "Building a first agent", 60),
            ("ma-03", "Tool use and planning", 60),
            ("ma-04", "Retrieval-augmented generation intro", 60),
            ("ma-05", "Safety and responsible AI checks", 45),
        ),
    ),
    Course(
        course_id="made-with-ml",
        title="Made With ML",
        category="machine-learning",
        level="intermediate",
        source_url="https://github.com/GokuMohandas/Made-With-ML",
        skills=("ml-workflow", "experimentation", "mlops-basics"),
        lessons=_lessons(
            ("mm-01", "The ML workflow end to end", 60),
            ("mm-02", "Data, features and validation", 75),
            ("mm-03", "Training and evaluation discipline", 75),
            ("mm-04", "Serving models as APIs", 60),
            ("mm-05", "Monitoring and iteration", 45),
        ),
    ),
    Course(
        course_id="ml-for-beginners",
        title="ML for Beginners (Microsoft)",
        category="machine-learning",
        level="beginner",
        source_url="https://github.com/microsoft/ML-For-Beginners",
        skills=("scikit-learn", "classification", "regression"),
        lessons=_lessons(
            ("mb-01", "ML concepts and data prep", 45),
            ("mb-02", "Regression with scikit-learn", 60),
            ("mb-03", "Classification basics", 60),
            ("mb-04", "Clustering and model evaluation", 60),
        ),
    ),
    Course(
        course_id="fastai-practical",
        title="Practical Deep Learning (fast.ai)",
        category="deep-learning",
        level="intermediate",
        source_url="https://course.fast.ai/",
        skills=("deep-learning", "transfer-learning", "vision-basics"),
        lessons=_lessons(
            ("fd-01", "Training a first model quickly", 60),
            ("fd-02", "The data block and learners", 75),
            ("fd-03", "Transfer learning for images", 75),
            ("fd-04", "Text classification workflows", 60),
        ),
    ),
    Course(
        course_id="google-ml-crash-course",
        title="Google Machine Learning Crash Course",
        category="machine-learning",
        level="beginner",
        source_url="https://developers.google.com/machine-learning/crash-course",
        skills=("ml-concepts", "tensorflow-intro", "fairness-basics"),
        lessons=_lessons(
            ("gm-01", "ML basics and linear models", 45),
            ("gm-02", "Training loss and optimizers", 45),
            ("gm-03", "Neural networks intro", 60),
            ("gm-04", "Data quality and fairness checks", 45),
        ),
    ),
    Course(
        course_id="kaggle-learn",
        title="Kaggle Learn Micro-courses",
        category="machine-learning",
        level="beginner",
        source_url="https://www.kaggle.com/learn",
        skills=("pandas", "data-viz", "intro-ml"),
        lessons=_lessons(
            ("kg-01", "Pandas essentials", 45),
            ("kg-02", "Data visualization habits", 45),
            ("kg-03", "Intro to machine learning", 60),
            ("kg-04", "Feature engineering basics", 60),
        ),
    ),
    Course(
        course_id="rag-techniques",
        title="RAG Techniques",
        category="rag",
        level="intermediate",
        source_url="https://github.com/NirDiamant/RAG_Techniques",
        skills=("rag", "chunking", "retrieval-evaluation"),
        lessons=_lessons(
            ("rg-01", "How RAG pipelines work", 45),
            ("rg-02", "Chunking strategies compared", 60),
            ("rg-03", "Hybrid search and reranking", 60),
            ("rg-04", "Evaluating retrieval quality", 60),
            ("rg-05", "Graph and corrective RAG patterns", 60),
        ),
    ),
    Course(
        course_id="agents-towards-production",
        title="Agents Towards Production",
        category="ai-agents",
        level="advanced",
        source_url="https://github.com/NirDiamant/agents-towards-production",
        skills=("orchestration", "guardrails", "observability"),
        lessons=_lessons(
            ("ap-01", "Production agent architecture", 60),
            ("ap-02", "Guardrails and approval gates", 60),
            ("ap-03", "Tracing and failure recovery", 60),
            ("ap-04", "Cost and latency budgets", 45),
        ),
    ),
    Course(
        course_id="llm-course",
        title="LLM Course (llabonne)",
        category="llms",
        level="intermediate",
        source_url="https://github.com/mlabonne/llm-course",
        skills=("llm-fundamentals", "fine-tuning-concepts", "quantization"),
        lessons=_lessons(
            ("ll-01", "How transformer LLMs work", 60),
            ("ll-02", "Prompting and structured outputs", 60),
            ("ll-03", "Quantized local inference concepts", 60),
            ("ll-04", "Evaluation and safety checks", 60),
        ),
    ),
    Course(
        course_id="owasp-llm-top10",
        title="OWASP Top 10 for LLM Applications",
        category="security",
        level="intermediate",
        source_url=(
            "https://github.com/OWASP/www-project-top-10-for-large-language-model-applications"
        ),
        skills=("prompt-injection", "data-leakage", "llm-threat-modeling"),
        lessons=_lessons(
            ("ow-01", "Prompt injection defenses", 45),
            ("ow-02", "Sensitive information disclosure", 45),
            ("ow-03", "Supply-chain and tool misuse risks", 60),
            ("ow-04", "Excessive agency controls", 45),
        ),
    ),
    Course(
        course_id="fsdl-text-recognizer",
        title="Full Stack Deep Learning — Text Recognizer",
        category="deep-learning",
        level="intermediate",
        source_url="https://github.com/full-stack-deep-learning/fsdl-text-recognizer",
        skills=("vision-models", "ml-system-design", "deployment"),
        lessons=_lessons(
            ("fs-01", "Problem framing for ML systems", 60),
            ("fs-02", "Data pipelines for vision models", 75),
            ("fs-03", "Training and debugging loops", 75),
            ("fs-04", "Shipping model APIs responsibly", 60),
        ),
    ),
    Course(
        course_id="prompt-engineering",
        title="Prompt Engineering Short Courses (DeepLearning.AI)",
        category="llms",
        level="beginner",
        source_url="https://www.deeplearning.ai/short-courses/",
        skills=("prompting", "structured-outputs", "evaluation"),
        lessons=_lessons(
            ("pe-01", "Prompt patterns that work", 40),
            ("pe-02", "Structured outputs and JSON mode", 45),
            ("pe-03", "Few-shot examples and templates", 45),
            ("pe-04", "Testing prompts before shipping", 45),
        ),
    ),
    Course(
        course_id="trading-fundamentals",
        title="Trading Fundamentals and Backtesting Concepts",
        category="trading",
        level="intermediate",
        source_url="https://github.com/freqtrade/freqtrade",
        skills=("backtesting-concepts", "risk-management", "paper-trading"),
        license_note=(
            "Linked project is GPL-3.0: study concepts only, do not copy code "
            "into JARVIS without a license decision."
        ),
        lessons=_lessons(
            ("tf-01", "Markets, orders and fees basics", 45),
            ("tf-02", "Backtesting pitfalls and overfitting", 60),
            ("tf-03", "Risk limits and position sizing", 60),
            ("tf-04", "Paper trading and journaling discipline", 45),
        ),
    ),
)

COURSE_INDEX: dict[str, Course] = {course.course_id: course for course in COURSES}


@dataclass
class _UserProgress:
    completed: dict[str, set[str]] = field(default_factory=dict)
    scores: dict[str, dict[str, float]] = field(default_factory=dict)


class LearningLab:
    """Tracks lesson completion per user; users never share progress rows."""

    def __init__(self) -> None:
        self._users: dict[str, _UserProgress] = {}

    def _progress(self, user_id: str) -> _UserProgress:
        return self._users.setdefault(user_id, _UserProgress())

    @staticmethod
    def _course(course_id: str) -> Course:
        try:
            return COURSE_INDEX[course_id]
        except KeyError:
            raise ValueError(f"Unknown course: {course_id}") from None

    def complete_lesson(
        self,
        user_id: str,
        course_id: str,
        lesson_id: str,
        score: float | None = None,
    ) -> None:
        course = self._course(course_id)
        if lesson_id not in {lesson.lesson_id for lesson in course.lessons}:
            raise ValueError(f"Unknown lesson {lesson_id} in course {course_id}.")
        if score is not None and not 0.0 <= score <= 1.0:
            raise ValueError("Score must be between 0.0 and 1.0.")
        progress = self._progress(user_id)
        progress.completed.setdefault(course_id, set()).add(lesson_id)
        if score is not None:
            progress.scores.setdefault(course_id, {})[lesson_id] = score

    def mastery(self, user_id: str, course_id: str) -> float:
        """Fraction of lessons completed (0.0 .. 1.0) for one user/course."""
        course = self._course(course_id)
        progress = self._users.get(user_id)
        if progress is None or not course.lessons:
            return 0.0
        done = len(progress.completed.get(course_id, set()))
        return done / len(course.lessons)

    def weak_lessons(self, user_id: str, course_id: str) -> list[str]:
        """Completed lessons scored below 0.8 — candidates for review."""
        self._course(course_id)
        progress = self._users.get(user_id)
        if progress is None:
            return []
        scores = progress.scores.get(course_id, {})
        return sorted(lesson_id for lesson_id, s in scores.items() if s < 0.8)

    def next_lesson(self, user_id: str, course_id: str) -> Lesson | None:
        course = self._course(course_id)
        progress = self._users.get(user_id)
        done = progress.completed.get(course_id, set()) if progress else set()
        for lesson in course.lessons:
            if lesson.lesson_id not in done:
                return lesson
        return None

    def recommend_next(self, user_id: str) -> Course | None:
        """Next course to study: weakest started course, else first beginner."""
        progress = self._users.get(user_id)
        started = [
            course
            for course in COURSES
            if progress and progress.completed.get(course.course_id)
        ]
        if started:
            weakest = min(started, key=lambda c: self.mastery(user_id, c.course_id))
            if self.mastery(user_id, weakest.course_id) < 1.0:
                return weakest
        for course in COURSES:
            if course.level == "beginner" and self.mastery(user_id, course.course_id) < 1.0:
                return course
        for course in COURSES:
            if self.mastery(user_id, course.course_id) < 1.0:
                return course
        return None

    def export_progress(self, user_id: str) -> dict[str, object]:
        """JSON-safe snapshot for later persistence (Phase 6 storage)."""
        progress = self._users.get(user_id)
        if progress is None:
            return {"completed": {}, "scores": {}}
        return {
            "completed": {
                cid: sorted(ids) for cid, ids in progress.completed.items()
            },
            "scores": {
                cid: dict(scores) for cid, scores in progress.scores.items()
            },
        }
