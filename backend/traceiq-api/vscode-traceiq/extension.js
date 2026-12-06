const vscode = require('vscode');
const fs = require('node:fs/promises');
const path = require('node:path');

async function openSource(root, source) {
    const actual = await fs.realpath(path.resolve(root, source.file));
    const relative = path.relative(root, actual);
    if (!relative || relative === '..' || relative.startsWith('..' + path.sep)
        || path.isAbsolute(relative) || path.extname(actual) !== '.java') {
        throw new Error('The source candidate is outside the approved Java workspace.');
    }
    const document = await vscode.workspace.openTextDocument(vscode.Uri.file(actual));
    const line = source.line >= source.start && source.line <= source.end ? source.line : source.start;
    if (line < 1 || line > document.lineCount) throw new Error('This source location is stale.');
    return vscode.window.showTextDocument(document, {selection: document.lineAt(line - 1).range});
}

function activate(context) {
    const documents = new Map();
    const backend = 'http://127.0.0.1:8083';
    const endpoint = '/api/v3/investigations';
    const integrationKey = 'traceiq.approvedWorkspace';

    async function request(url, options = {}, auth = true) {
        const headers = {'Content-Type': 'application/json'};
        if (auth) {
            const token = await context.secrets.get('traceiq.jwt');
            if (!token) throw new Error('Run TraceIQ: Sign in first.');
            headers.Authorization = 'Bearer ' + token;
        }
        const response = await fetch(backend + url, {...options, headers, redirect: 'error',
            signal: AbortSignal.timeout(20000)});
        if (!response.ok) {
            if (response.status === 401 && auth) await context.secrets.delete('traceiq.jwt');
            throw new Error('TraceIQ returned HTTP ' + response.status);
        }
        return response.json();
    }

    function command(name, run) {
        context.subscriptions.push(vscode.commands.registerCommand('traceiq.' + name, async () => {
            try { await run(); }
            catch (error) { vscode.window.showErrorMessage('TraceIQ: ' + error.message); }
        }));
    }

    async function workspace() {
        if (!vscode.workspace.isTrusted || vscode.workspace.workspaceFolders?.length !== 1) {
            throw new Error('Open a single trusted local workspace.');
        }
        const uri = vscode.workspace.workspaceFolders[0].uri;
        if (uri.scheme !== 'file') throw new Error('A local file workspace is required.');
        return fs.realpath(uri.fsPath);
    }

    async function approvedWorkspace() {
        const root = await workspace();
        if (context.workspaceState.get(integrationKey) !== root) {
            throw new Error('Run TraceIQ: Approve current workspace first.');
        }
        const project = await request(endpoint + '/project');
        if (await fs.realpath(project.root) !== root) throw new Error('The backend project no longer matches this workspace.');
        return root;
    }

    command('login', async () => {
        const email = await vscode.window.showInputBox({prompt:'TraceIQ email', ignoreFocusOut:true});
        if (!email) return;
        const password = await vscode.window.showInputBox({prompt:'TraceIQ password', password:true, ignoreFocusOut:true});
        if (!password) return;
        const result = await request('/api/v1/users/login', {method:'POST',
            body:JSON.stringify({email,password})}, false);
        if (typeof result.token !== 'string') throw new Error('Login returned no token.');
        await context.secrets.store('traceiq.jwt', result.token);
        await context.workspaceState.update(integrationKey, undefined);
        vscode.window.showInformationMessage('TraceIQ signed in.');
    });

    command('connect', async () => {
        const root = await workspace();
        const choice = await vscode.window.showWarningMessage(
            'Allow local TraceIQ to investigate source from this workspace?', {modal:true}, 'Approve');
        if (choice !== 'Approve') return;
        const project = await request(endpoint + '/project');
        if (await fs.realpath(project.root) !== root) {
            throw new Error('Set TRACEIQ_PROJECT_ROOT to this workspace in the backend first.');
        }
        await context.workspaceState.update(integrationKey, root);
        vscode.window.showInformationMessage('TraceIQ indexed ' + project.indexedFiles + ' Java files.');
    });

    command('investigate', async () => {
        await approvedWorkspace();
        const editor = vscode.window.activeTextEditor;
        const selected = editor?.document.getText(editor.selection);
        const mode = await vscode.window.showQuickPick(['Logs or stack trace', 'API response']);
        if (!mode) return;
        const evidence = selected || await vscode.window.showInputBox({prompt:'Paste error evidence', ignoreFocusOut:true});
        if (!evidence) return;
        const input = mode === 'API response' ? {response:evidence} : {logs:evidence};
        if (mode === 'API response') {
            const route = await vscode.window.showInputBox({prompt:'Endpoint path, such as /api/payments'});
            if (route) input.endpoint = route;
            const method = await vscode.window.showQuickPick(['GET','POST','PUT','PATCH','DELETE']);
            if (method) input.method = method;
        }
        const result = await request(endpoint,{method:'POST',body:JSON.stringify(input)});
        vscode.window.showInformationMessage('Investigation #' + result.id + ' queued. Run TraceIQ: Open investigation result to check progress.');
    });

    command('results', async () => {
        const root = await approvedWorkspace();
        const page = await request(endpoint);
        const selected = await vscode.window.showQuickPick(page.content.map(row => ({
            label:'#' + row.id + ' · ' + row.status, description:row.endpoint || '', id:row.id
        })), {placeHolder:'Choose a recent investigation'});
        if (!selected) return;
        const row = await request(endpoint + '/' + selected.id);
        if (!row.report) { vscode.window.showInformationMessage('Investigation is ' + row.status); return; }
        const report = row.report;
        const finding = report.finding;
        const candidate = report.candidates[(finding?.candidate ?? 0) - 1];
        const sources = [
            ...report.reportedLocations.map(source => ({
                label:'Reported frame · ' + source.filePath, source:{file:source.filePath, line:source.lineNumber,
                    start:source.methodStartLine, end:source.methodEndLine}
            })),
            ...report.candidates.map(source => ({
                label:'Candidate · ' + source.file + ' · ' + source.signature,
                source:{file:source.file, line:source.startLine, start:source.startLine, end:source.endLine}
            }))
        ];
        const action = await vscode.window.showQuickPick([
            ...(candidate && finding.replacement ? [{label:'Show proposed change as a diff', action:'diff'},
                {label:'Copy proposed Java',action:'copy'}] : []), ...sources
        ], {placeHolder:finding?.cause || report.verification});
        if (!action) return;
        if (action.action === 'copy') {
            await vscode.env.clipboard.writeText(finding.replacement);
        } else if (action.action === 'diff') {
            const id = String(row.id);
            const left = vscode.Uri.parse('traceiq-proposal:/' + id + '/original.java');
            const right = vscode.Uri.parse('traceiq-proposal:/' + id + '/proposed.java');
            documents.set(left.toString(), candidate.code);
            documents.set(right.toString(), finding.replacement);
            await vscode.commands.executeCommand('vscode.diff', left, right, 'TraceIQ #' + id + ' · suggested, unvalidated');
        } else {
            await openSource(root, action.source);
        }
    });

    context.subscriptions.push(vscode.workspace.registerTextDocumentContentProvider('traceiq-proposal', {
        provideTextDocumentContent:uri => documents.get(uri.toString()) || ''
    }));
}

module.exports = {activate, openSource};
