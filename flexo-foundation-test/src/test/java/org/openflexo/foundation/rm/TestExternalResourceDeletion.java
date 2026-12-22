package org.openflexo.foundation.rm;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.openflexo.foundation.DefaultFlexoServiceManager;
import org.openflexo.foundation.FlexoEditingContext;
import org.openflexo.foundation.FlexoServiceManager;
import org.openflexo.foundation.fml.FMLCompilationUnit;
import org.openflexo.foundation.fml.FMLTechnologyAdapter;
import org.openflexo.foundation.fml.rm.CompilationUnitResource;
import org.openflexo.foundation.resource.DefaultResourceCenterService;
import org.openflexo.foundation.resource.DirectoryResourceCenter;
import org.openflexo.foundation.resource.FlexoResourceCenterService;
import org.openflexo.foundation.technologyadapter.TechnologyAdapterService;

/** CORE-D-111: the watcher forgets a removed unit without executing a model deletion. */
public class TestExternalResourceDeletion {

	private static final String A_URI = "http://openflexo.org/test/external-deletion/A.fml";
	private static final String B_URI = "http://openflexo.org/test/external-deletion/B.fml";

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private FlexoServiceManager services;
	private DirectoryResourceCenter center;
	private FMLTechnologyAdapter adapter;
	private Path root;

	@Before
	public void setUp() throws Exception {
		services = new DefaultFlexoServiceManager(null, false, false) {
			@Override
			protected FlexoResourceCenterService createResourceCenterService(boolean enableDirectoryWatching) {
				return DefaultResourceCenterService.getNewInstance(false, false, false);
			}

			@Override
			protected FlexoEditingContext createEditingContext() {
				return FlexoEditingContext.createInstance(false);
			}
		};
		TechnologyAdapterService adapters = services.getTechnologyAdapterService();
		adapter = adapters.getTechnologyAdapter(FMLTechnologyAdapter.class);
		adapters.activateTechnologyAdapter(adapter, true);
		root = folder.newFolder().toPath();
		FlexoResourceCenterService centers = services.getResourceCenterService();
		center = DirectoryResourceCenter.instanciateNewDirectoryResourceCenter(root.toFile(), centers);
		centers.addToResourceCenters(center);
		center.stopDirectoryWatching();
	}

	@After
	public void tearDown() {
		if (services != null) {
			services.stopAllServices();
		}
	}

	@Test
	public void deletedDirectoryIsUnregisteredAndCanBeRecreated() throws Exception {
		Path bFile = writeUnit("B", "@URI(\"" + B_URI + "\")\nmodel B { concept Item {} }\n");
		Path bDir = bFile.getParent();
		CompilationUnitResource oldB = unit(B_URI);
		FMLCompilationUnit oldModel = oldB.getCompilationUnit();
		assertNotNull(oldModel.getVirtualModel().getFlexoConcept("Item"));
		writeUnit("A", "import [\"" + B_URI + "\"];\n@URI(\"" + A_URI + "\")\nmodel A {}\n");
		CompilationUnitResource a = unit(A_URI);
		FMLCompilationUnit importer = a.getCompilationUnit();
		assertNotNull(importer.lookupFlexoConceptWithName("Item"));
		assertSame(oldModel, importer.getElementImports().get(0).getReferencedObject());
		a.addToDependencies(oldB);

		// The watcher need only report the directory, and duplicate notifications must do no harm.
		Files.delete(bFile);
		Files.delete(bDir);
		center.fileDeleted(bDir.toFile());
		center.fileDeleted(bFile.toFile());

		assertUnregistered(oldB, bFile);
		assertFalse(oldB.isLoaded());
		assertSame(a, unit(A_URI));
		assertNull(importer.lookupFlexoConceptWithName("Item"));
		assertNull(importer.getElementImports().get(0).getReferencedObject());
		assertFalse(a.getDependencies().contains(oldB));
		assertTrue(a.hasErrors());

		writeUnit("B", "@URI(\"" + B_URI + "\")\nmodel B { concept Replacement {} }\n");
		CompilationUnitResource replacement = unit(B_URI);
		assertNotNull(replacement);
		assertNotSame(oldB, replacement);
		assertTrue(a.getDependencies().contains(replacement));
		assertFalse(a.hasErrors());
		assertSame(replacement.getCompilationUnit(), importer.getElementImports().get(0).getReferencedObject());
		assertNotNull(importer.lookupFlexoConceptWithName("Replacement"));
		assertNull(importer.lookupFlexoConceptWithName("Item"));
	}

	@Test
	public void mainFileDeletionKeepsUnsavedChangesAndOtherFiles() throws Exception {
		Path bFile = writeUnit("B", "@URI(\"" + B_URI + "\")\nmodel B {}\n");
		Path sidecar = Files.writeString(bFile.resolveSibling("notes.txt"), "keep");
		CompilationUnitResource oldB = unit(B_URI);
		FMLCompilationUnit oldModel = oldB.getCompilationUnit();
		oldModel.setIsModified();

		Files.delete(bFile);
		center.fileDeleted(bFile.toFile());

		assertUnregistered(oldB, bFile);
		assertSame(oldModel, oldB.getLoadedResourceData());
		assertTrue(oldB.isModified());
		assertTrue(Files.exists(sidecar));
		assertFalse(Files.exists(bFile));

		// The directory was never deleted: it is the main file's creation that the watcher reports.
		Files.writeString(bFile, "@URI(\"" + B_URI + "\")\nmodel B {}\n");
		center.fileAdded(bFile.toFile());
		assertNotNull(unit(B_URI));
		assertNotSame(oldB, unit(B_URI));
	}

	private Path writeUnit(String name, String source) throws Exception {
		Path directory = Files.createDirectory(root.resolve(name + ".fml"));
		Path result = Files.writeString(directory.resolve(name + ".fml"), source);
		center.fileAdded(directory.toFile());
		return result;
	}

	private CompilationUnitResource unit(String uri) {
		return services.getVirtualModelLibrary().getCompilationUnitResource(uri);
	}

	private void assertUnregistered(CompilationUnitResource resource, Path artefact) {
		String uri = resource.getURI();
		assertNull(unit(uri));
		assertNull(center.retrieveResource(uri));
		assertNull(services.getResourceManager().getResource(uri));
		assertNull(adapter.getTechnologyContextManager().getResourceWithURI(uri));
		assertNull(adapter.getCompilationUnitResourceFactory().getRegisteredResource(artefact.toFile()));
		assertFalse(adapter.getVirtualModelRepository(center).getAllResources().contains(resource));
		assertFalse(adapter.getGlobalRepository(center).getAllResources().contains(resource));
	}
}
