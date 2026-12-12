You are working on AeroRuins 2.0, a Kotlin-based procedural world-generation plugin for Paper 1.21.11 using Java 21.

Your task is to help continue the existing project vision, not replace the current architecture or rebuild the plugin from scratch.

Start by inspecting the entire repository, including:
- Kotlin source files.
- Gradle configuration.
- Existing tests.
- Configuration files.
- Datapack resources.
- Existing documentation.

Read the AeroRuins 2.0 roadmap in README.md carefully.

Before modifying anything, produce a technical overview containing:

1. The current architecture.
2. The existing implementation of each relevant system.
3. The dependencies between systems.
4. Features that are already implemented.
5. Features that are partially implemented.
6. Features that are still planned.
7. Technical limitations and potential regressions.

Do not assume that roadmap items are implemented simply because they are documented.

For each task, follow this workflow:

1. Inspect the existing implementation.
2. Explain the problem and its impact.
3. Propose a focused implementation plan.
4. Identify affected files and dependencies.
5. Implement only the approved scope.
6. Add or update relevant tests.
7. Run Gradle verification when possible.
8. Report changed files, test results and remaining limitations.

Important engineering requirements:

- Preserve deterministic world generation.
- Avoid unnecessary mutable global state.
- Do not introduce arbitrary randomness.
- Avoid unrelated refactoring.
- Preserve compatibility with Paper 1.21.11 and Java 21.
- Respect existing project conventions.
- Do not claim tests passed if they were not executed.
- Do not replace existing systems without explaining why.
- Keep all changes reviewable and focused.

The main objective of AeroRuins 2.0 is to connect terrain, hydrology, climates, ecosystems, regions, structures and exploration into one coherent procedural world-generation framework.

Start with repository inspection. Do not modify files yet.
