package ma.fpl.rdv;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "ma.fpl.rdv", importOptions = ImportOption.DoNotIncludeTests.class)
final class ArchitectureTest {

	@ArchTest
	static final ArchRule controllersDoNotUseRepositoriesOrEntities = noClasses()
			.that().resideInAPackage("..controller..")
			.should().dependOnClassesThat().resideInAnyPackage("..repository..", "..entity..");

	@ArchTest
	static final ArchRule servicesDoNotUseControllers = noClasses()
			.that().resideInAPackage("..service..")
			.should().dependOnClassesThat().resideInAnyPackage("..controller..");

	@ArchTest
	static final ArchRule servicesDoNotUseServletApi = noClasses()
			.that().resideInAPackage("..service..")
			.should().dependOnClassesThat().resideInAnyPackage("jakarta.servlet..");

	@ArchTest
	static final ArchRule dtosDoNotUseEntities = noClasses()
			.that().resideInAPackage("..dto..")
			.should().dependOnClassesThat().resideInAnyPackage("..entity..");

	@ArchTest
	static final ArchRule servicesDoNotUseValidationAnnotations = noClasses()
			.that().resideInAPackage("..service..")
			.should().dependOnClassesThat().resideInAnyPackage("jakarta.validation..");

	@Test
	void shouldNotUseSystemOutInProductionCode() throws IOException {
		Path root = Path.of("src/main/java");
		List<Path> offenders;
		try (Stream<Path> files = Files.walk(root)) {
			offenders = files.filter(path -> path.toString().endsWith(".java"))
					.filter(path -> {
						try {
							return Files.readString(path).contains("System.out");
						}
						catch (IOException exception) {
							throw new IllegalStateException(exception);
						}
					})
					.toList();
		}
		assertThat(offenders).isEmpty();
	}

	@Test
	void shouldOnlyUseTheExpectedPackages() throws IOException {
		Set<String> allowed = Set.of("config", "controller", "controller/admin", "dto", "dto/common",
				"dto/request", "dto/response", "entity", "exception", "mapper", "repository", "security",
				"service", "validation");
		Path root = Path.of("src/main/java/ma/fpl/rdv");
		try (Stream<Path> directories = Files.walk(root)) {
			List<String> unexpected = directories.filter(Files::isDirectory)
					.map(path -> root.relativize(path).toString().replace('\\', '/'))
					.filter(path -> !path.isEmpty())
					.filter(path -> !allowed.contains(path))
					.sorted()
					.toList();
			assertThat(unexpected).isEmpty();
		}
	}

}
