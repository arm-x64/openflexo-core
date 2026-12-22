package org.openflexo.foundation.resource;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.openflexo.foundation.DefaultFlexoServiceManager;
import org.openflexo.foundation.localization.LocalizationService;

/** CORE-D-109: a service manager configured without watching must not start a resource-center watcher. */
public class TestDirectoryWatchingFlag {

	@Rule
	public final TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Test
	public void disabledWatchingDoesNotCreateDirectoryWatcher() throws Exception {
		DefaultFlexoServiceManager manager = newManager(false);
		try {
			FlexoResourceCenterService service = manager.getResourceCenterService();
			DirectoryResourceCenter center = DirectoryResourceCenter.instanciateNewDirectoryResourceCenter(
					temporaryFolder.newFolder(), service);
			assertNotNull(center);
			try {
				assertFalse(service.isDirectoryWatchingEnabled());
				assertNull(center.getDirectoryWatcher());
			} finally {
				center.stopDirectoryWatching();
			}
		} finally {
			manager.stopAllServices();
		}
	}

	@Test
	public void enabledWatchingIsForwarded() {
		DefaultFlexoServiceManager manager = newManager(true);
		try {
			assertTrue(manager.getResourceCenterService().isDirectoryWatchingEnabled());
		} finally {
			manager.stopAllServices();
		}
	}

	private static DefaultFlexoServiceManager newManager(boolean watch) {
		return new DefaultFlexoServiceManager(null, watch, false) {
			@Override
			protected LocalizationService createLocalizationService(String relativePath) {
				LocalizationService service = super.createLocalizationService(relativePath);
				service.setAutomaticSaving(false);
				return service;
			}
		};
	}
}
