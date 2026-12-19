# Agent Families, Skills & Courses Catalog

## Agent families (36) — profiles on one shared runtime, not 36 models

Personal management · research/deep-research · web retrieval ·
programming · Android dev · Python dev · backend/API · frontend ·
databases · defensive cybersecurity · privacy audit · data analysis ·
math/science · education · writing/editing · translation · content ·
YouTube · image understanding · documents/PDF · speech recognition ·
voice generation · productivity · calendar/reminders · workflow
automation · business analysis · finance education · sysadmin ·
testing/QA · model evaluation · ML · knowledge management · travel ·
accessibility · general problem solving.

Expansion order follows capability, not count: personal assistant +
research + phone/device first (with PR #9/#10), then coding, then
business modules (master prompt Phases 8–13). Every profile needs:
id, role, instructions, allowed skills/tools, permissions, model
preference, memory scope, resource limits, safety policy, verification
rule, and at least one behavior test.

## Skills (initial registry categories)

Existing permission vocabulary (`backend/app/schemas/skill.py`):
`network, files_read, files_write, microphone, camera, notifications`
— reviewed per skill by `permission_review.py` (execution stays
disabled until the Phase 4 tool gateway). Initial functional bundles
planned: search/research, summarization, file reading, OCR,
document extraction, text processing, coding assistance, data
analysis, voice processing, knowledge retrieval, workflow execution,
Android assistance, system diagnostics, tutoring.

## Courses in the Learning Lab (18 courses, 83 lessons — metadata only)

Implemented in `backend/app/core/learning_catalog.py` with per-user
progress, weak-lesson detection and next-course recommendation:

Python Foundations · FastAPI · Kotlin/Android · Jetpack Compose ·
Hugging Face Agents Course · Microsoft AI Agents for Beginners ·
Made With ML · ML for Beginners · fast.ai Practical DL · Google ML
Crash Course · Kaggle Learn · RAG Techniques · Agents Towards
Production · LLM Course · OWASP LLM Top 10 · Full Stack Deep Learning ·
Prompt Engineering (DeepLearning.AI) · Trading Fundamentals.

Lesson titles are original planning summaries; course content stays at
the linked providers under their own licenses. Completing lessons
improves retrieval/instructions/progress tracking — it does **not**
retrain model weights on this hardware.

## Emotions

`backend/app/core/emotion.py`: deterministic EN + Roman-Urdu mood
estimator (neutral/happy/excited/calm/focused/grateful/concerned/sad/
angry/tired) with negation handling, smoothing across messages, and a
tone hint for replies. Text-only by design; voice affect is a later,
opt-in phase. Wiring into `/ai/chat` and Android happens with the
Phase 2 brain / Phase 7 voice work.

## Owner's Google Drive folder

The linked Drive folder could not be opened from the sandbox
(host allowlist), so **nothing was ingested from it** and no claim is
made about its contents. To train from it later: download/export the
files into this repo (proposed `courses/` folder, license-checked per
item) or share individual file links. Ingestion = documents in
memory/RAG (Phase 5), never silent weight training.

## Business tracks added 2026-12-19 (owner request)

`backend/app/core/business_courses.py` adds 18 more courses
(YouTube automation/faceless, Amazon FBA/wholesale, Shopify/
dropshipping, eBay/Walmart reselling, digital marketing/SEO,
Meta/Google ads, AI automation, freelancing, DaVinci video editing),
registered into the same Learning Lab index for per-user progress.
Full link list with seekhne ka order aur warnings:
`docs/COURSE_LINKS.md`. Total catalog: 36 courses.
