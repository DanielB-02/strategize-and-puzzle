package io.github.danielb_02.strategizeandpuzzle.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;
import java.util.regex.Pattern;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Static checks from docs/project-plan.md (Backend: layers) that aren't about layers:
 * nothing queries the database on a timer, every incoming field has a maximum, and the client never names
 * its colour (the server derives it from the seat token).
 */
@AnalyzeClasses(
        packages = ServerRulesArchitectureTest.SERVER,
        importOptions = ImportOption.DoNotIncludeTests.class)
class ServerRulesArchitectureTest {

    static final String SERVER = "io.github.danielb_02.strategizeandpuzzle.server";
    private static final String MESSAGE = SERVER + ".message..";
    private static final Pattern COLOUR = Pattern.compile("(?i).*colou?r.*");

    private static final String INCOMING_PACKAGE = SERVER + ".message.in";
    private static final String OUTGOING_PACKAGE = SERVER + ".message.out";

    /**
     * An incoming message: a class in message.in, the records the client sends to the server. Outgoing records
     * live in message.out. {@link #everyMessageRecordIsInOrOut} makes sure no record escapes both, so a record
     * can't skip the checks on incoming fields by its name or place.
     */
    private static final DescribedPredicate<JavaClass> INCOMING = DescribedPredicate.describe(
            "incoming message records (in message.in)",
            type -> type.getPackageName().equals(INCOMING_PACKAGE)
                    || type.getPackageName().startsWith(INCOMING_PACKAGE + "."));

    // --- Nothing queries the database on a timer (docs/brief.md, Hosting constraints) ---

    @ArchTest
    static final ArchRule noScheduledMethods = noMethods()
            .should().beAnnotatedWith(Scheduled.class)
            .because("nothing may query the database on a timer (Neon would never scale to zero)");

    @ArchTest
    static final ArchRule noSchedulingSetUp = noClasses()
            .should().beAnnotatedWith(EnableScheduling.class)
            .orShould().dependOnClassesThat().areAssignableTo(TaskScheduler.class)
            .because("nothing may query the database on a timer (Neon would never scale to zero)");

    // --- Incoming messages ---

    @ArchTest
    static final ArchRule everyMessageRecordIsInOrOut = classes()
            .that().resideInAPackage(MESSAGE)
            .and().areAssignableTo(Record.class)
            .should().resideInAnyPackage(INCOMING_PACKAGE + "..", OUTGOING_PACKAGE + "..")
            .allowEmptyShould(true)
            .because("a message record is incoming (message.in, checked below) or outgoing (message.out)");

    @ArchTest
    static final ArchRule incomingMessagesAreRecords = noClasses()
            .that(INCOMING)
            .and().areNotInterfaces()
            .and().doNotHaveSimpleName("package-info")
            .should(notBeARecord())
            .allowEmptyShould(true)
            .because("message holds every record in and out (docs/brief.md, Architecture)");

    @ArchTest
    static final ArchRule everyIncomingFieldHasAMaximum = fields()
            .that().areDeclaredInClassesThat(INCOMING)
            .and().areNotStatic()
            .should(haveAMaximum())
            .allowEmptyShould(true)
            .because("every incoming field has @Size or @Max (docs/brief.md, Architecture)");

    @ArchTest
    static final ArchRule noIncomingColourField = fields()
            .that().areDeclaredInClassesThat(INCOMING)
            .and().areNotStatic()
            .should(notBeAColour())
            .allowEmptyShould(true)
            .because("the server derives a player's colour from the seat token, never from the client");

    private static ArchCondition<JavaClass> notBeARecord() {
        return new ArchCondition<>("not be a record") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                boolean record = type.isAssignableTo(Record.class);
                events.add(new SimpleConditionEvent(type, !record, type.getName() + " is a record"));
            }
        };
    }

    /**
     * {@code @Size} on text, collections, maps and arrays, {@code @Max} on numbers. Three types carry their own
     * maximum and need neither: booleans, enums, and a nested message record, which must then carry
     * {@code @Valid} so that its own limits are checked.
     */
    private static ArchCondition<JavaField> haveAMaximum() {
        return new ArchCondition<>("have @Size or @Max") {
            @Override
            public void check(JavaField field, ConditionEvents events) {
                JavaClass type = field.getRawType();
                boolean ok;
                String problem;
                if (type.isEquivalentTo(boolean.class) || type.isEquivalentTo(Boolean.class) || type.isEnum()) {
                    ok = true;
                    problem = "";
                } else if (type.isAssignableTo(Record.class) && type.getPackageName().startsWith(SERVER + ".message")) {
                    ok = field.isAnnotatedWith(Valid.class);
                    problem = "is a nested message without @Valid";
                } else {
                    ok = field.isAnnotatedWith(Size.class) || field.isAnnotatedWith(Max.class);
                    problem = "has neither @Size nor @Max";
                }
                events.add(new SimpleConditionEvent(field, ok, field.getFullName() + " " + problem));
            }
        };
    }

    private static ArchCondition<JavaField> notBeAColour() {
        return new ArchCondition<>("not name a colour") {
            @Override
            public void check(JavaField field, ConditionEvents events) {
                boolean colour = COLOUR.matcher(field.getName()).matches()
                        || COLOUR.matcher(field.getRawType().getSimpleName()).matches();
                events.add(new SimpleConditionEvent(field, !colour, field.getFullName() + " names a colour"));
            }
        };
    }
}
