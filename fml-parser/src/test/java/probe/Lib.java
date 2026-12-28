package probe;

/** Present on the classpath, but a dependency is missing at initialization (CORE-D-126). */
public class Lib {
	private static final Object LIBRARY = missingLibrary();

	private static Object missingLibrary() {
		throw new NoClassDefFoundError("probe/MissingLibrary");
	}
}
