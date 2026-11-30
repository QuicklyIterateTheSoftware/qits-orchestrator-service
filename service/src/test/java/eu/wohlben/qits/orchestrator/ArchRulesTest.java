package eu.wohlben.qits.orchestrator;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import eu.wohlben.qits.archrules.IdRules;

/**
 * qits-2910's id rules over this service: a bare {@code UUID.randomUUID()} (or a reference to
 * {@code UUID::randomUUID}) outside a method annotated {@code @RandomUuid} fails the build.
 * Minted run, step and event ids go through {@code Ids.newId()} instead.
 */
@AnalyzeClasses(packages = "eu.wohlben.qits.orchestrator", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchRulesTest {

  @ArchTest static final ArchTests IDS = ArchTests.in(IdRules.class);
}
