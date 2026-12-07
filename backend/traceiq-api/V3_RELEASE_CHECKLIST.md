# TraceIQ V3 release checklist

- [x] Verify actual dashboard sign-in, project selection, re-indexing, connection, disconnection, API submission, file upload and report rendering. Captured a synthetic dashboard screenshot in the browser tool.
- [x] Run the twelve release scenarios and record their report IDs and results.
- [x] Review and test the null-tier and zero-amount corrections in isolated copies.
- [x] Resolve stale endpoint submission and verify the final report in the dashboard.
- [x] Review V3 authorization, source handling, the model boundary and Kafka behavior.
- [x] Run the final Maven regression without cleaning the active checkout. The stable candidate passed 83 tests with no failures, errors or skips. The earlier 78-test clean build used an isolated copy.
- [x] Update the README, architecture, demo guide, implementation notes and test report. Browser screenshots were captured in the chat; the README includes the text examples and verification links.
- [x] Update the learning guide, add the complete production file index, and publish 57 code-specific interview questions and answers.
- [x] Review the staged implementation for secrets and runtime artifacts. Exclude `witch -c v2`.
- [x] Confirm all five demo services are ready and verify authenticated retrieval of historical reports.

The release is published only to `origin/v3` after staging and verification. The remote head is checked against the local commit after the push.

The working branch is `v3`. The unrelated `witch -c v2` file is outside the backend workspace and remains excluded. Clean builds use an isolated source copy to preserve live reports and runtime evidence under `target/v3-live`. Browser reports 45 and 46 cover API submission and real log upload. Report 47 confirms the corrected Logs mode omits the previous API route. The isolated zero-amount regression passed. The final live replay is tracked in `target/v3-live/release-candidate-scenarios.json`.
