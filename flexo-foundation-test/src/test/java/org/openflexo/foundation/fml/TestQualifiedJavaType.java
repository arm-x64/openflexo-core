package org.openflexo.foundation.fml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.openflexo.connie.type.UnresolvedType;
import org.openflexo.foundation.resource.DirectoryResourceCenter;
import org.openflexo.foundation.test.OpenflexoTestCase;

/** CORE-D-126. Load two sibling units even when a qualified Java type cannot be linked. */
public class TestQualifiedJavaType extends OpenflexoTestCase {

	private static final String URI = "http://openflexo.org/test/qualified/";

	@Rule
	public TemporaryFolder staging = new TemporaryFolder();

	public static class Broken {
		private static final Object LIBRARY = missingLibrary();

		private static Object missingLibrary() {
			throw new NoClassDefFoundError("probe/MissingLibrary");
		}
	}

	private void writeUnit(DirectoryResourceCenter center, String name, String type) throws IOException {
		File folder = staging.newFolder(name + ".fml");
		Files.writeString(folder.toPath().resolve(name + ".fml"), "@URI(\"" + URI + name + ".fml\")\n@Version(\"0.1\")\n"
				+ "model " + name + " {\n\t" + type + " data;\n\tString name;\n}\n");
		copyIntoResourceCenter(folder, center);
	}

	private FMLCompilationUnit load(String name) throws Exception {
		var resource = serviceManager.getVirtualModelLibrary().getCompilationUnitResource(URI + name + ".fml");
		assertNotNull(name, resource);
		FMLCompilationUnit unit = resource.getResourceData();
		assertNotNull(name, unit);
		assertEquals(String.class, unit.getVirtualModel().getDeclaredProperty("name").getType());
		return unit;
	}

	@Test
	public void bothUnitsLoad() throws Exception {
		instanciateTestServiceManager();
		DirectoryResourceCenter center = makeNewDirectoryResourceCenter();
		writeUnit(center, "WithBrokenType", Broken.class.getName());
		writeUnit(center, "Other", "java.io.File");
		FMLCompilationUnit broken = load("WithBrokenType");
		assertTrue(broken.getVirtualModel().getDeclaredProperty("data").getType() instanceof UnresolvedType);
		assertTrue(broken.getPrettyPrintDelegate().getSemanticAnalysisWarnings().stream()
				.anyMatch(w -> w.getMessage().contains(Broken.class.getName()) && w.getMessage().contains("NoClassDefFoundError")));
		FMLCompilationUnit other = load("Other");
		assertEquals(File.class, other.getVirtualModel().getDeclaredProperty("data").getType());
		assertTrue(other.getPrettyPrintDelegate().getSemanticAnalysisWarnings().isEmpty());
	}
}
