package org.openflexo.foundation.fml.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.openflexo.foundation.fml.parser.TestFMLReindent.parse;

import java.lang.reflect.Type;

import org.junit.BeforeClass;
import org.junit.Test;
import org.openflexo.connie.type.UnresolvedType;
import org.openflexo.foundation.fml.FMLCompilationUnit;

/** CORE-D-126. A qualified Java type without an import must not prevent the unit from loading. */
public class TestCoreD126 {

	@BeforeClass
	public static void initServiceManager() {
		TestFMLReindent.initServiceManager();
	}

	@Test
	public void qualifiedTypeWithMissingDependency() throws Exception {
		String source = "model Broken {\n\tprobe.Lib data;\n\tString name;\n}\n";
		FMLCompilationUnit unit = parse(source);
		Type type = unit.getVirtualModel().getDeclaredProperty("data").getType();
		assertTrue(type instanceof UnresolvedType);
		assertEquals("probe.Lib", ((UnresolvedType) type).getUnresolvedTypeName());
		assertEquals(String.class, unit.getVirtualModel().getDeclaredProperty("name").getType());
		assertTrue(unit.getNormalizedFML(), unit.getNormalizedFML().contains("probe.Lib data;"));
		var warnings = unit.getPrettyPrintDelegate().getSemanticAnalysisWarnings();
		assertEquals(warnings.toString(), 1, warnings.size());
		String message = warnings.get(0).getMessage();
		assertTrue(message, message.contains("probe.Lib") && message.contains("NoClassDefFoundError")
				&& message.contains("probe/MissingLibrary"));
		assertEquals(source.indexOf("probe.Lib"), warnings.get(0).getOffset());
		assertEquals("probe.Lib".length(), warnings.get(0).getLength());

		FMLCompilationUnit reparsed = parse(unit.getNormalizedFML());
		assertEquals(unit.getNormalizedFML(), reparsed.getNormalizedFML());
		assertEquals(1, reparsed.getPrettyPrintDelegate().getSemanticAnalysisWarnings().size());
	}

	@Test
	public void absentClassIsNotALinkageFailure() throws Exception {
		FMLCompilationUnit unit = parse("model Other {\n\tprobe.Absent data;\n}\n");
		assertTrue(unit.getVirtualModel().getDeclaredProperty("data").getType() instanceof UnresolvedType);
		assertTrue(unit.getPrettyPrintDelegate().getSemanticAnalysisWarnings().isEmpty());
	}
}
