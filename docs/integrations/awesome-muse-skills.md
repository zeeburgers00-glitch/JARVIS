# External Agent Skills: Awesome Muse Skills

Upstream: https://github.com/aicodedecode/awesome-muse-skills

This is a large Agent Skills-format collection. Its README describes original MIT skills and separately attributed third-party imports with their own licenses. The README's visible badge counts and prose totals are not fully consistent, so JARVIS must not hard-code a claimed total or assume every entry has the same license.

## JARVIS storage support

The JARVIS skill manifest now accepts three optional fields:

- `instructions`: up to 50,000 characters of portable skill instructions.
- `source_url`: HTTPS attribution URL for the exact upstream skill.
- `source_license`: the license recorded for that specific source item.

Example registration:

```http
POST /api/v1/skills
Content-Type: application/json
```

```json
{
  "skill_id": "research-brief-example",
  "name": "Research Brief",
  "description": "Creates a source-backed research brief.",
  "category": "research",
  "instructions": "Workflow instructions copied from the reviewed SKILL.md.",
  "source_url": "https://github.com/aicodedecode/awesome-muse-skills/blob/main/skills/example/SKILL.md",
  "source_license": "MIT"
}
```

Imported skills are created **disabled**. Their markdown instructions are inert data: the current JARVIS runtime does not interpret or execute arbitrary imported instructions. Enabling a manifest does not grant it a runtime handler; `POST /api/v1/skills/{id}/run` still rejects skills without an approved built-in `runtime_tool_id`.

## Import policy

Before importing a skill:

1. Read its full `SKILL.md`, including frontmatter and referenced files.
2. Preserve the exact upstream HTTPS source URL and per-item license.
3. Reject missing or incompatible license metadata rather than assuming MIT.
4. Review instructions for secret exfiltration, prompt injection, destructive shell commands, arbitrary downloads/installers, and unsafe network/file access.
5. Map the category to JARVIS's supported categories and keep permissions least-privilege.
6. Register it disabled; only a separately implemented and tested runtime handler may execute it.

Do not bulk-copy every upstream directory into the JARVIS runtime. Imported third-party skills retain their own license terms. Prefer a curated, lazy-import workflow and retain attribution.

## Current scope and limitations

This change adds storage fields and API-level validation for attributed skill instructions. It does **not** yet synchronize the upstream catalog, import all skills, translate all 31 upstream categories, or make imported prompts executable. Those require a separate catalog-sync/importer and a real, permission-checked execution runtime.

## Source

- Catalog: https://github.com/aicodedecode/awesome-muse-skills
- Skill format: https://github.com/aicodedecode/awesome-muse-skills#what-are-muse-skills
- License and attribution rules: https://github.com/aicodedecode/awesome-muse-skills#curated-imports--2560-skills-from-the-ecosystem
