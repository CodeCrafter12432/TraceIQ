# TraceIQ local extension

The extension uses the local backend at http://127.0.0.1:8083. Start the backend with TRACEIQ_PROJECT_ROOT set to the Java workspace and TRACEIQ_PROJECT_OWNER set to your TraceIQ email.

Launch an isolated VS Code extension host from PowerShell:

~~~powershell
code --extensionDevelopmentPath="$PWD/vscode-traceiq" "$PWD/banking-demo"
~~~

Use the command palette to sign in, approve the current workspace, investigate selected error text, and open an investigation result. Select a source entry to highlight its line. Suggested changes open as a virtual diff and can be copied to the clipboard. They are never applied to the workspace.

Authentication tokens use VS Code SecretStorage. The workspace approval is local to the VS Code workspace and the backend still enforces its own configured owner. Source navigation checks the real target path against the approved root.
