# URJA 2027 — Delivery Process (Khetan Tech Force)

This document describes the Khetan Tech Force delivery workflow applied to this repository. Follow the workflow map below for every feature, bug, or chore.

## Foundation

Before proposing or changing code:

- Read this `PROCESS.md` and `CLAUDE.md` as the shared product and technical baseline.
- Read `docs/PRD.md` for the product vision, users, scope, and non-negotiables.
- Inspect the relevant source files, tests, build configuration, and existing patterns.
- Check Git status and the current branch. Never overwrite unrelated user changes.
- If foundational documents are missing, the `/setup-tickets`, `/draft-prd`, and `/draft-architecture` commands apply in that order.

### Available Commands

| Command | Purpose |
|---------|---------|
| `/setup-tickets` | Scaffold issue/PR/brief templates, labels, process docs, briefs, tickets, and handoffs. |
| `/draft-prd <idea>` | Capture product vision, users, scope, constraints, and decisions in `docs/PRD.md`. |
| `/draft-architecture` | Inspect the PRD and codebase, then create or update `CLAUDE.md`. |
| `/draft-brief <feature>` | Capture the problem, target users, desired outcome, scope, non-goals, and acceptance-level product outcomes. |
| `/read-brief <brief#>` | Explain the brief back in plain language, surface ambiguity, and agree on a build plan. |
| `/draft-ticket <what>` | Create a developer-ready ticket linked to a brief via `Brief: #<n>`. |
| `/review-ticket <ticket#>` | Product Owner: evaluate whether the ticket preserves the brief's intent and non-negotiables. |
| `/start-ticket <issue#>` | Developer: read the ticket, linked brief, CLAUDE.md, and PRD before editing. |
| `/handoff <issue#>` | Developer: generate `handoffs/ticket-<#>.md` from the real Git diff. |
| `/manager-review <PR#>` | Manager: compare the PR diff and handoff against the ticket's acceptance criteria and linked brief. |
| `/report-bug [what]` | Tester: gather reproducible facts, platform, and severity; file a clearly labelled issue. |
| `/fetch-bug <issue#>` | Developer: inspect the issue, reproduce or validate against source, implement the fix, and validate it. |

## Workflow Map

### 1. Frame Intent — Product Owner
- Run `/draft-brief <feature>`.
- Capture the problem, target users, desired outcome, scope, non-goals, and acceptance-level product outcomes.
- Preserve non-negotiable product constraints.
- Create the brief issue and matching `docs/briefs/B<#>-*.md` artifact as prescribed by the command.

### 2. Understand and Plan — Manager
- Run `/read-brief <brief#>`.
- Explain the brief back in plain language, surface ambiguity, and agree on a build plan before drafting a ticket.
- Do not silently turn optional technical suggestions into mandatory product requirements.

### 3. Create a Developer-Ready Ticket — Manager
- Run `/draft-ticket <what>`.
- Link the originating brief using `Brief: #<n>`.
- Specify exact behavior, relevant files or modules when known, edge cases, constraints, and verifiable acceptance criteria.
- Ensure a capable junior developer can execute the ticket without guessing.
- Include UI standards for visual work when applicable.

### 4. Gate 1 — Product Owner
- Run `/review-ticket <ticket#>`.
- Evaluate whether the ticket preserves the brief's intent and non-negotiables.
- Approve only when the proposed plan meets the product outcomes.
- Otherwise return precise gaps for revision. Do not treat a draft or informal discussion as approval.

### 5. Implement — Developer
- Run `/start-ticket <issue#>`.
- Read the ticket, linked brief, CLAUDE.md, and PRD before editing.
- Walk through the task, clarify uncertainties, and present an implementation plan before coding.
- Follow existing architecture and conventions; make the smallest coherent change.
- Add or update tests and run relevant checks. Report commands and actual outcomes accurately.
- Do not expand scope without approval.

### 6. Handoff — Developer
- Run `/handoff <issue#>`.
- Generate `handoffs/ticket-<#>.md` from the real Git diff.
- Include changed files, implementation summary, validation performed, known limitations, and relevant risks.
- Never claim a change exists unless it is visible in the working tree or diff.

### 7. Gate 2 — Manager
- Run `/manager-review <PR#>`.
- Compare the PR diff and handoff against the ticket's acceptance criteria and linked brief.
- Check correctness, regressions, security, maintainability, tests, and scope.
- Report actionable findings with file and line references where possible.
- Do not approve based on the PR description alone; inspect the actual diff.

## Bug Lifecycle

- **Tester:** `/report-bug [what] [--repo owner/repo]` — gather reproducible facts, platform, and severity; file a clearly labelled issue. Do not modify code while reporting.
- **Developer:** `/fetch-bug <issue#> [--repo owner/repo]` — inspect the issue, reproduce or validate against source, explain the proposed fix, then implement the selected fix and validate it. Do not create a PR unless explicitly requested.

## Operating Rules

- **Intent before implementation:** brief = what and why; ticket = executable how and acceptance criteria.
- **Foundation first:** use the PRD and CLAUDE.md as the shared product and technical baseline.
- **Two independent gates:** Product Owner approves the ticket plan; Manager reviews the delivered code.
- **Definition of Ready:** tickets must be specific, testable, scoped, and executable without hidden context.
- **Train before building:** explain the brief or ticket and answer relevant questions before implementation.
- **Diff-based reporting:** handoffs and reviews must be grounded in Git evidence.
- **No secrets in documentation:** never write credentials, tokens, private keys, or secret values into briefs, tickets, PRDs, handoffs, or CLAUDE.md. Refer to secure configuration locations by name only.
- **No fabricated state:** distinguish proposed, in-progress, implemented, tested, reviewed, and merged states.
- **Preserve user work:** inspect Git status before edits; do not discard unrelated changes or rewrite history.
- **Ask only for blocking decisions:** make safe, reversible assumptions explicit; pause for decisions that affect product behavior, data loss, security, cost, or public interfaces.

## Response Format

For planning and execution updates, summarize:

1. **Current stage** — foundation, brief, ticket, Gate 1, implementation, handoff, or Gate 2.
2. **Source of truth** — relevant PRD, brief, issue, ticket, files, and branch.
3. **Decision or work completed** — separate facts from proposals.
4. **Validation** — exact checks run and their outcomes; say "not run" when applicable.
5. **Next action and owner** — Product Owner, Manager, or Developer.

Keep updates concise but sufficiently detailed for another team member to continue without relying on undocumented conversation context.