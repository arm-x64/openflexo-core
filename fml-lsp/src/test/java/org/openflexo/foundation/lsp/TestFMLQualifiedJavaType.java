package org.openflexo.foundation.lsp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.DidChangeTextDocumentParams;
import org.eclipse.lsp4j.DidOpenTextDocumentParams;
import org.eclipse.lsp4j.DocumentSymbol;
import org.eclipse.lsp4j.DocumentSymbolParams;
import org.eclipse.lsp4j.InitializeParams;
import org.eclipse.lsp4j.InitializedParams;
import org.eclipse.lsp4j.MessageActionItem;
import org.eclipse.lsp4j.MessageParams;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.PublishDiagnosticsParams;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.ShowMessageRequestParams;
import org.eclipse.lsp4j.TextDocumentContentChangeEvent;
import org.eclipse.lsp4j.TextDocumentIdentifier;
import org.eclipse.lsp4j.TextDocumentItem;
import org.eclipse.lsp4j.VersionedTextDocumentIdentifier;
import org.eclipse.lsp4j.WorkspaceFolder;
import org.eclipse.lsp4j.launch.LSPLauncher;
import org.eclipse.lsp4j.services.LanguageClient;
import org.eclipse.lsp4j.services.TextDocumentService;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** CORE-D-126: a qualified Java type without an import fails to link in the editor. */
public class TestFMLQualifiedJavaType {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	public static class Broken {
		private static final Object LIBRARY = missingLibrary();

		private static Object missingLibrary() {
			throw new NoClassDefFoundError("probe/MissingLibrary");
		}
	}

	private final LinkedBlockingQueue<PublishDiagnosticsParams> published = new LinkedBlockingQueue<>();
	private TextDocumentService documents;

	private String unit(String name, String text) throws Exception {
		String file = name + ".fml";
		return Files.writeString(folder.newFolder(file).toPath().resolve(file), text).toUri().toString();
	}

	private List<Diagnostic> diagnostics(String uri) throws Exception {
		PublishDiagnosticsParams params = published.poll(60, TimeUnit.SECONDS);
		assertNotNull("No diagnostics for " + uri, params);
		assertEquals(uri, params.getUri());
		return params.getDiagnostics();
	}

	private List<DocumentSymbol> properties(String uri) throws Exception {
		var symbols = documents.documentSymbol(new DocumentSymbolParams(new TextDocumentIdentifier(uri))).get(60, TimeUnit.SECONDS);
		assertEquals(1, symbols.size());
		return symbols.get(0).getRight().getChildren();
	}

	private void change(String uri, int version, String text) {
		documents.didChange(new DidChangeTextDocumentParams(new VersionedTextDocumentIdentifier(uri, version),
				List.of(new TextDocumentContentChangeEvent(text))));
	}

	private static void assertUnresolved(Diagnostic error, String type) {
		assertEquals(DiagnosticSeverity.Error, error.getSeverity());
		assertEquals(new Range(new Position(3, 2), new Position(3, 2 + type.length() + " data;".length())), error.getRange());
		assertTrue(error.getMessage(), error.getMessage().contains("Unresolved type " + type));
	}

	@Test
	public void linkageWarningIsLocalToTheType() throws Exception {
		String valid = "@URI(\"http://openflexo.org/test/lsp/A.fml\")\n@Version(\"0.1\")\nmodel A {\n  java.io.File data;\n  String name;\n}\n";
		String other = "@URI(\"http://openflexo.org/test/lsp/B.fml\")\n@Version(\"0.1\")\nmodel B {\n  int count;\n}\n";
		String a = unit("A", valid);
		String b = unit("B", other);
		String type = Broken.class.getName();
		String broken = valid.replace("java.io.File", type);

		PipedInputStream serverIn = new PipedInputStream();
		PipedInputStream clientIn = new PipedInputStream();
		LSPService service = FMLLanguageServerLauncher.startStandaloneServer(LSPTransport.stdio(serverIn, new PipedOutputStream(clientIn)), 0);
		try (PipedOutputStream clientOut = new PipedOutputStream(serverIn)) {
			var launcher = LSPLauncher.createClientLauncher(new Client(), clientIn, clientOut);
			var server = launcher.getRemoteProxy();
			launcher.startListening();
			InitializeParams params = new InitializeParams();
			params.setWorkspaceFolders(List.of(new WorkspaceFolder(folder.getRoot().toURI().toString(), "workspace")));
			server.initialize(params).get(10, TimeUnit.SECONDS);
			server.initialized(new InitializedParams());
			service.getWorkspace().waitLoaded(60, TimeUnit.SECONDS);
			documents = server.getTextDocumentService();

			documents.didOpen(new DidOpenTextDocumentParams(new TextDocumentItem(b, "fml", 1, other)));
			assertEquals(List.of(), diagnostics(b));

			// Only the buffer mentions Broken, so the first failure still names the missing library.
			documents.didOpen(new DidOpenTextDocumentParams(new TextDocumentItem(a, "fml", 1, broken)));
			List<Diagnostic> diagnostics = diagnostics(a);
			assertEquals(diagnostics.toString(), 2, diagnostics.size());
			Diagnostic warning = diagnostics.stream().filter(d -> d.getSeverity() == DiagnosticSeverity.Warning).findFirst()
					.orElseThrow(() -> new AssertionError(diagnostics));
			assertEquals("fml", warning.getSource());
			assertEquals(new Range(new Position(3, 2), new Position(3, 2 + type.length())), warning.getRange());
			assertEquals("Cannot load Java type " + type + ": java.lang.NoClassDefFoundError: probe/MissingLibrary", warning.getMessage());
			assertUnresolved(diagnostics.stream().filter(d -> d.getSeverity() == DiagnosticSeverity.Error).findFirst()
					.orElseThrow(() -> new AssertionError(diagnostics)), type);
			assertEquals(List.of("data", "name"), properties(a).stream().map(DocumentSymbol::getName).toList());

			// The change in A triggers a new analysis of the already open sibling.
			assertEquals(List.of(), diagnostics(b));
			DocumentSymbol count = properties(b).get(0);
			assertEquals("count", count.getName());
			assertEquals("int", count.getDetail());

			// A missing class has only the ordinary validation error. Repairing the type clears it too.
			change(a, 2, valid.replace("java.io.File", "probe.Absent"));
			List<Diagnostic> absent = diagnostics(a);
			assertEquals(absent.toString(), 1, absent.size());
			assertUnresolved(absent.get(0), "probe.Absent");
			assertEquals(List.of(), diagnostics(b));
			change(a, 3, valid);
			assertEquals(List.of(), diagnostics(a));
			assertEquals(List.of(), diagnostics(b));
		} finally {
			service.stop();
		}
	}

	private class Client implements LanguageClient {
		@Override
		public void publishDiagnostics(PublishDiagnosticsParams params) {
			published.add(params);
		}

		@Override
		public void telemetryEvent(Object object) {
		}

		@Override
		public void showMessage(MessageParams message) {
		}

		@Override
		public CompletableFuture<MessageActionItem> showMessageRequest(ShowMessageRequestParams params) {
			return CompletableFuture.completedFuture(null);
		}

		@Override
		public void logMessage(MessageParams message) {
		}
	}
}
