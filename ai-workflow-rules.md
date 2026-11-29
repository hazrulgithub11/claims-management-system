# AI Workflow Rules

> Rules for every AI agent (and human) working in this repo. Single source for **how work is done**. What to build: [project-overview.md](project-overview.md). How it is designed: [architecture.md](architecture.md). How code looks: [code-standards.md](code-standards.md).
>
> The brief says: "AI is your primary working interface … What we are evaluating is how you direct, challenge, and override it … You sign off every line you submit." These rules exist so the owner can do exactly that.

## 1. Who does what

| Party | Role in this project |
|---|---|
| **Owner** (Muhammad) | Final authority. Confirms requirements and decisions, reviews and signs off every line, answers OPEN QUESTIONs. |
| **Research & documentation assistant** (Grok Bot, used for the planning phase) | Researched official docs and versions, wrote these documents, ADRs, specs and tickets. Does not write application code in this project. |
| **Implementing AI coding agent** ("the implementer") | Builds the app ticket by ticket from these documents, writes tests, keeps docs and tracker in sync, commits verified work. Does not need any chat history: the repo docs are the source of truth. |

Collaboration rule: when the implementer finds a gap or conflict in the docs, it does not guess silently. It applies §6 (ambiguity handling), writes the result into the docs, and flags it in the tracker for the owner.

## 2. Read order before any work
1. [README.md](README.md) — map and setup
2. [project-overview.md](project-overview.md) — requirements and scope
3. [architecture.md](architecture.md) — design, versions, lifecycle, API index
4. [code-standards.md](code-standards.md) — conventions and mandatory tests
5. this file
6. [progress-tracker.md](progress-tracker.md) — current milestone, open questions, known bugs
7. The ticket you are working on (`tickets/NNN-*.md`) and its linked feature spec in `feature-specs/`
8. Any ADR the ticket or spec links to

## 3. Core principles
1. **Docs first.** Documentation is the source of truth. If code and docs disagree, stop and resolve it (fix the code, or update the doc with a recorded reason).
2. **Plan before code.** No non-trivial change without a short written plan (§4).
3. **No hallucinated requirements.** Never add a business rule, field, role permission, status or metric that is not in the brief, the owner's confirmed spec, or a PROPOSED item already in these docs. If you think one is needed, add it as an OPEN QUESTION with a default (§6).
4. **Label everything.** CONFIRMED (brief/owner) vs PROPOSED (planning decision) vs OPEN QUESTION. Keep labels when you edit.
5. **Don't silently change decisions.** CONFIRMED decisions change only with the owner's instruction. PROPOSED decisions change only with a new/superseding ADR or a recorded note in the tracker.
6. **One source per topic.** Do not copy rules between files; link to the owning file. Ownership: requirements → project-overview; design, versions, lifecycle, API index → architecture; endpoint details → feature specs; conventions and tests → code-standards; process → this file; status → progress-tracker; AI interaction log → AI-WORKING-JOURNAL.
7. **Backend first, end-to-end.** The brief weights the backend. Finish and test backend tickets for a flow before polishing its UI. Prefer one flow working end-to-end over many half-built ones.
8. **Verify before claiming.** Never say "done" or "works" without running the checks in §7.
9. **Time box.** Hard cap 5 hours total for the build. If a ticket runs long, cut scope (record what was cut in the tracker), don't extend the cap.

## 4. Standard workflow for each ticket

```text
pick ticket → read spec/ADRs → plan → (research if needed) → test-first → implement → validate → update docs/tracker/journal → commit
```

1. **Pick** the lowest-numbered ticket in the current phase whose dependencies are done (see [tickets/README.md](tickets/README.md)). Mark it "in progress" in the tracker.
2. **Read** the ticket, the linked feature spec, and linked ADRs.
3. **Plan** (5–15 lines, in the session or in the commit body): files to touch, tests to write, risks, any open question involved.
4. **Research** only if needed: use official documentation for the versions in [architecture.md §1](architecture.md#1-technology-stack-and-versions). Spring Boot here is **4.x** (Spring Security 7, Jackson 3) — do not paste Spring Boot 3 / Security 6 examples without checking them.
5. **Test first** where practical (§5 `tdd`): write the failing test from the acceptance criteria, then the code.
6. **Implement** the smallest change that meets the acceptance criteria. Follow [code-standards.md](code-standards.md).
7. **Validate** (§7).
8. **Update** the tracker (ticket done, test status, any new known bug or decision), the spec/ADR if anything changed, and the AI journal if you challenged/overrode AI output or the owner overrode you.
9. **Commit** with a Conventional Commit message referencing the ticket (`feat(assignments): atomic pickup (#015)`).

## 5. Using skills

The owner has installed skill packs in his AI tools. Use them as below **if your tool has them**. If a skill is not available in your tool, follow the plain-language steps given here — they are enough on their own.

| Skill (pack) | Use it for | Plain-language equivalent |
|---|---|---|
| `ce-brainstorm` (Compound Engineering) | Exploring options when a ticket hides a real design choice | List 2–3 options with pros/cons before choosing; record the choice (ADR if significant) |
| `ce-plan` (Compound Engineering) | Writing the per-ticket plan (§4 step 3) or a phase plan | Short plan: files, tests, risks, order |
| `ce-work` (Compound Engineering) | Executing a written plan or ticket end-to-end | Implement → test → validate, step by step |
| `lfg` (Compound Engineering) | Fully autonomous plan→implement→ship pipeline | **Use with care.** Only for small, fully specified tickets; it must still stop before pushing or opening PRs, because the owner must review and sign off every line. Never use it across several tickets at once. |
| `grill-with-docs` (Matt Pocock skills) | Stress-testing a plan or design against these docs, and updating glossary/ADRs as decisions are made | Ask hard "what if" questions (races, permissions, invalid states) and write the answers into the docs |
| `to-spec` (Matt Pocock skills) | Turning a new, agreed requirement into a feature spec in `feature-specs/` | Use the spec template sections of the existing specs |
| `to-tickets` (Matt Pocock skills) | Splitting a spec into small, independently verifiable tickets in `tickets/` | Follow the ticket template in [tickets/README.md](tickets/README.md) |
| `tdd` (Matt Pocock skills) | Red → green → refactor for each acceptance criterion | Write the failing test first, make it pass, then tidy |
| `diagnosing-bugs` (Matt Pocock skills) | Systematic debugging of failing tests or errors | Reproduce → isolate → hypothesise → verify the fix with a test |
| `code-review` (Matt Pocock skills) | Reviewing the diff before each commit/PR | Check against the ticket, spec, code standards, security rules |
| `reverse-engineer-anything` (REA) | Inspecting compiled binaries / packaged apps | **Not needed in this project.** There is nothing to reverse engineer; all code is written from scratch. Listed only because it is installed. |

Skill outputs are suggestions. The docs in this repo win over any skill default (e.g. a skill's default folder names or ticket format).

## 6. Ambiguity handling
When the brief, owner spec and docs do not answer a question:
1. Check the brief (authority on requirements) and the owner's confirmed decisions in [project-overview.md](project-overview.md).
2. If still unclear, choose the **simplest defensible option** that does not invent business behaviour.
3. Record it in [progress-tracker.md § Outstanding decisions](progress-tracker.md#outstanding-decisions--open-questions) as `OQ-xx` with the default you used, marked PROPOSED, and reference it from the spec.
4. Continue working; do not block on the owner for minor technical decisions (CONFIRMED, owner: "don't ask for confirmation on minor decisions").
5. If the question changes a CONFIRMED item or the core lifecycle/permissions, implement the default only if it is reversible, and flag it clearly for the owner.

Where the owner spec and the brief conflict, the brief wins unless the owner explicitly overrode it (overrides listed in [project-overview.md §8](project-overview.md#8-owner-overrides-of-the-brief-confirmed-owner)).

## 7. Validation before commit
- Backend: `./mvnw verify` passes (unit + integration tests with Testcontainers; Docker must be running).
- Frontend: `npm run build` (type-check + build) and `npm run lint` pass.
- The ticket's acceptance criteria are each covered by a test or, for UI, by a manual check written in the tracker.
- For phase ends: run the app locally (README "Planned local setup") and click through the affected flow.
- Fix compile errors and failing tests before moving to the next ticket or phase (CONFIRMED, owner).
- Never mark a test as skipped/disabled to get green without recording it as a known bug.

## 8. Feature specs
- Every major feature has a spec in `feature-specs/` with: objective, business requirements (labelled), user stories, Given/When/Then acceptance criteria, business rules, API (endpoints, DTO shapes, status and error codes), database implications, authorization, edge cases, tests, open questions.
- Do not implement a feature that has no spec. New feature → write the spec first (`to-spec`), get it into the tracker, then tickets.
- When behaviour changes during implementation, update the spec in the same commit.

## 9. Tickets and GitHub issues
- `tickets/NNN-title.md` are the implementation tasks, ordered by phase. Each links to its spec, lists acceptance criteria, labels (`phase:N`, `area:…`) and dependencies.
- `tickets/issues.json` holds the same tickets ready for GitHub issue creation in the owner's repository (`hazrulgithub11/claims-management-system`, CONFIRMED by owner). The owner (or an agent with the owner's explicit go-ahead) creates them; see [tickets/README.md](tickets/README.md) for the command.
- Once issues exist, reference the issue number in commits (`(#15)`) and keep ticket files as the detailed source.
- New work discovered during implementation → new ticket file (next free number) + tracker entry. Keep tickets small: one endpoint/use case or one page each, verifiable on its own.

## 10. Updating the tracker and the journal
- [progress-tracker.md](progress-tracker.md): update after **every** ticket — status, tests, known bugs, new open questions, current milestone.
- [AI-WORKING-JOURNAL.md](AI-WORKING-JOURNAL.md) (required by the brief): add an entry whenever the owner asks the AI for something significant, and record what was **accepted**, **challenged** and **overridden**, with one-line reasons. Facts only — do not invent entries or rewrite history. It does not need to be polished.

## 11. Things the implementer must not do
- Add Kafka, Redux, a second backend service, or another database (CONFIRMED decisions).
- Add staff-management screens or let the API create staff accounts (CONFIRMED).
- Use the insurer's name, logo or proprietary material (CONFIRMED).
- Deploy or host the app publicly (CONFIRMED).
- Commit secrets, real passwords or password hashes.
- Weaken a server-side check because the frontend "already hides the button".
- Fabricate report numbers or demo metrics that do not come from the database.
