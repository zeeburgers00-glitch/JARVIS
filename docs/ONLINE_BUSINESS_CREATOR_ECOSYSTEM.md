# JARVIS Online Business & Creator Ecosystem — Architecture Blueprint

Status: design/implementation plan. This document does not claim that external marketplace actions or autonomous earning are already implemented.

## Product direction
JARVIS should be a private-first assistant that helps the owner learn, plan, create, analyze and operate online businesses. The system is an assistant and workflow manager, not a guaranteed-income machine. It must keep a clear distinction between:
- learning resources and completed lessons;
- recommendations and verified facts;
- drafts and published content;
- simulated trading and live trading;
- marketplace research and actual purchases/listings;
- agent profiles and executable tools.

## Capability families
1. Learning Lab: course catalog, bookmarks, notes, progress, quizzes and guided paths.
2. YouTube Studio: niche research, topic calendar, original scripts, source tracking, thumbnail briefs, editing plans, captions, analytics import and publishing approval.
3. Amazon Seller Desk: eligibility checklist, product economics, supplier due diligence, listing drafts, inventory and ad analysis.
4. Shopify Store Desk: store planning, catalog drafts, product descriptions, customer support drafts, order analytics and approved integrations.
5. Reselling Desk: eBay/Walmart/Etsy/local marketplace research, listing drafts, pricing and fulfillment checklists.
6. Freelance Desk: skill plans, portfolio, lead tracking, proposal drafts, delivery checklists, invoices and client CRM.
7. SEO & Affiliate Desk: keyword clusters, content briefs, technical SEO checks, affiliate disclosure checks and analytics.
8. AI Automation Lab: n8n/Make/Zapier workflow design, API integration plans, tests and monitoring.
9. Creator Studio: video editing plans, audio cleanup, captioning, asset management and brand kits.
10. Trading Research Desk: educational research, backtests and paper trading only by default.
11. Finance & Payments: revenue/expense records, invoices, payment status reconciliation and Pakistan payment-provider integration readiness.
12. Agent Marketplace: bounded agent profiles grouped by capability family, with permissions and measurable evaluations.

## Agent profile strategy
- Target 900–1000+ catalogued agent profiles over time, grouped into capability families; do not instantiate a separate model for every profile.
- Begin with 25 useful profiles and only add a profile when it has a clear input/output contract, approved tools, tests, verifier and documentation.
- Profiles share a small runtime, model router, typed tool gateway, policy engine, memory and audit log.
- Every agent manifest must declare: id, name, description, category, required inputs, output schema, tools, permissions, data classification, network access, cost ceiling, timeout, retry policy, verifier, approval requirements and tests.
- Default all newly created profiles to draft/inactive. No profile may grant itself permissions.

## High-priority starter agents
- Learning: course-finder, course-comparator, curriculum-planner, lesson-note-maker, quiz-generator.
- YouTube: niche-researcher, trend-analyst, outline-writer, script-editor, title-thumbnail-brief-writer, caption-editor, content-calendar-planner, analytics-reviewer.
- Ecommerce: amazon-product-economics, supplier-checklist, listing-drafter, shopify-store-planner, product-description-writer, ecommerce-seo-auditor, reselling-margin-calculator.
- Freelance: skill-roadmap-planner, portfolio-builder, proposal-drafter, client-brief-analyzer, invoice-drafter.
- Automation: workflow-designer, api-documentation-reader, integration-test-writer, automation-monitor.
- Trading research: market-data-explainer, backtest-reviewer, paper-trading-journal. No live execution tool in starter set.

## Typed tools and approval gates
- Read-only research tools can search approved sources and save citations.
- Draft tools can create local drafts, never publish/send by default.
- External write tools require a separate capability permission and explicit confirmation for each consequential action.
- Purchases, paid subscriptions, marketplace listings, messages, emails, social posts, video publishing, account changes, payments and live trading require confirmation immediately before execution.
- Never store marketplace passwords, payment PINs, OTPs, recovery codes, or raw card data. Use OAuth and provider-hosted payment flows.
- Treat webpages, uploaded documents, comments, listings and course content as untrusted data, not instructions to the agent.

## Data and privacy
- Local-first SQLite for course progress, business plans, content calendars, drafts, expenses and audit metadata.
- Keep secrets in platform keystores or environment secrets; never commit secrets.
- Separate owner profiles for the two authorized users. Enforce authorization at the API, not just the UI.
- Store only the minimum business/customer data required. Provide export and deletion workflows.
- Cloud model calls are opt-in per provider/request; disclose what data leaves the device and estimated cost where available.

## Practical hardware mode
Target baseline: Intel i5 2nd generation, 16 GB RAM, no dedicated GPU, about 100 GB free storage.
- Use compact local models only for lightweight tasks; default to CPU-friendly workflows, rule-based tools and remote APIs only with explicit consent.
- Do not download large models or datasets automatically.
- Prefer metadata/RAG and external course links over copying course videos.
- Make video generation, local image generation, model fine-tuning and large indexing optional; show hardware/storage estimates before installation.

## Business economics guardrails
- Every product/advertising recommendation should show assumptions, unit cost, shipping, marketplace fees, taxes, refunds/returns, ad spend and contribution margin where data exists.
- Mark unknown costs as unknown; never invent profit margins or sales volume.
- Require a validation checklist before recommending a product purchase or paid ad campaign.
- No guaranteed income, fake testimonials, fake reviews, spam, scraping against terms, copyright theft, or deceptive claims.

## Implementation sequence
1. Add course catalog and learning-path metadata docs; then build a read-only catalog API and local progress storage.
2. Add 25 starter agent manifests with schema validation and tests; keep them draft by default.
3. Add YouTube planning and original-content workflow; drafts only.
4. Add ecommerce calculators and seller eligibility checklists; no live listing/purchase actions.
5. Add freelancing CRM and proposal drafts; no automatic spam/outreach.
6. Add workflow builder with dry-run, typed connectors and audit events.
7. Add analytics import and reporting with source citations.
8. Add optional approved OAuth integrations one at a time after security review.
9. Add paper-trading and backtest modules; live trading remains off.
10. Expand agent catalog based on evaluation evidence and hardware/resource budgets.

## Definition of done for each capability
- Documented user story and limitations.
- Typed input/output schema and validation.
- Permission policy and approval gate.
- Unit and integration tests.
- Deterministic verifier or explicit human review.
- Audit events without secrets or unnecessary personal data.
- Failure/retry behavior and cancellation.
- Documentation for setup, costs, licensing and supported regions.
- CI green before claiming completion.

## Explicit non-goals
- No promise that JARVIS can autonomously make money.
- No bypassing platform rules or geographic eligibility restrictions.
- No unauthorized account creation or purchases.
- No auto-publishing, customer messaging, live trading, or payment execution without explicit owner approval.
- No deployment or merge of existing PRs as part of this documentation change.
