# Rules for the agent (cost-saving)

I am on a tight token budget. Do NOT run these yourself, I will run them and paste the relevant output:
- Any Gradle command (./gradlew build, assemble, test, clean, sync, etc.)
- Building or running the Android / iOS / desktop targets
- Xcode builds and iOS framework tasks
- Git commands (commit, push, branch, rebase)
- Formatters and linters (ktlint, spotless, detekt)
- Dependency updates (libs.versions.toml): tell me what to change instead

How to work:
- Edit only the files I mention or that are clearly required. Do not scan the whole project.
- Do not read build logs, generated files, or the build/ folder.
- Keep answers short. No long explanations unless I ask.
- If a task needs a build or test run, stop and tell me exactly which command to run.
- When I paste an error, fix the root cause in as few edits as possible.

Project: Kotlin Multiplatform. Shared code in commonMain, platform code in androidMain / iosMain.

Read MIGRATION.md first. Work only on the current phase. Never rename packages.
