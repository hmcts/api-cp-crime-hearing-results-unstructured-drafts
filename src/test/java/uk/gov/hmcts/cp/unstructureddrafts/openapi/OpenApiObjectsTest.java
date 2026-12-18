package uk.gov.hmcts.cp.unstructureddrafts.openapi;

import org.junit.jupiter.api.Test;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.api.SendStatusApi;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.api.SubmissionApi;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.api.VersionsApi;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.Draft;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.DraftContent;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.CourtListSendStatusEntry;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.HearingSendStatus;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.NotificationStatus;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.PreviousValues;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.ResultApplication;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.ResultCase;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.ResultDefendant;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.ResultOffence;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.Rules;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.RulesProblem;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.SubmissionState;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.VersionCreated;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.VersionDetail;
import uk.gov.hmcts.cp.unstructureddrafts.openapi.model.VersionSummary;

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiObjectsTest {

    @Test
    void generated_apis_should_have_expected_methods() {
        assertThat(SubmissionApi.class).hasDeclaredMethods("getSubmission", "saveDraft", "discardDraftChanges");
        assertThat(SubmissionApi.class.getDeclaredMethods())
                .noneMatch(method -> method.getName().equals("getSubmissionById"));
        assertThat(VersionsApi.class).hasDeclaredMethods("submitVersion", "getVersions", "getVersion");
        assertThat(SendStatusApi.class).hasDeclaredMethods("getHearingSendStatus", "getCourtListSendStatus");
    }

    @Test
    void submission_state_should_have_expected_fields() {
        assertThat(SubmissionState.class).hasDeclaredFields("hearingId", "hearingDay", "submissionStatus",
                "draft", "submissionId", "latestVersion", "rules");
        assertThat(names(SubmissionState.class)).doesNotContain("submission", "lastSendOutcome", "state",
                "notificationStatus");
        assertThat(names(Rules.class)).containsExactlyInAnyOrder("canEdit", "canUpdate", "canSubmit");
        assertThat(Draft.class).hasDeclaredFields("draftVersion", "basedOnVersion", "hasUnsubmittedChanges",
                "updatedBy", "updatedAt", "reasonForUse", "priority", "announcedTime", "cases", "applications");
    }

    @Test
    void draft_tree_should_have_expected_fields() {
        assertThat(DraftContent.class).hasDeclaredFields("reasonForUse", "priority", "announcedTime", "cases",
                "applications");
        assertThat(ResultCase.class).hasDeclaredFields("caseId", "caseUrn", "defendants");
        assertThat(ResultDefendant.class).hasDeclaredFields("defendantId", "name", "selected", "offences");
        assertThat(ResultOffence.class).hasDeclaredFields("offenceId", "number", "title", "wording", "text",
                "changeType", "previousText");
        assertThat(ResultApplication.class).hasDeclaredFields("applicationId", "title", "subjectDefendantId",
                "linkedCaseIds", "text", "changeType", "previousText", "offences");
    }

    @Test
    void reason_for_use_should_be_a_string_code_with_wording_on_versions_only() throws NoSuchFieldException {
        assertThat(field(DraftContent.class, "reasonForUse")).isEqualTo(String.class);
        assertThat(Arrays.stream(DraftContent.class.getDeclaredFields()).map(Field::getName))
                .doesNotContain("reasonForUseText");
        assertThat(Arrays.stream(Draft.class.getDeclaredFields()).map(Field::getName))
                .doesNotContain("reasonForUseText");
        assertThat(VersionSummary.class).hasDeclaredFields("reasonForUse", "reasonForUseText");
        assertThat(VersionDetail.class).hasDeclaredFields("reasonForUse", "reasonForUseText", "previous");
        assertThat(PreviousValues.class).hasDeclaredFields("reasonForUse", "reasonForUseText", "priority",
                "announcedTime");
    }

    @Test
    void tree_should_have_no_hearing_level() {
        assertThat(VersionDetail.class).hasDeclaredFields("cases", "applications");
        assertThat(Arrays.stream(VersionDetail.class.getDeclaredFields()).map(Field::getName))
                .doesNotContain("hearings");
    }

    @Test
    void users_should_be_referred_to_by_id_only() throws NoSuchFieldException {
        assertThat(field(Draft.class, "updatedBy")).isEqualTo(UUID.class);
        assertThat(field(VersionDetail.class, "submittedBy")).isEqualTo(UUID.class);
    }

    @Test
    void dates_and_times_should_map_to_java_time() throws NoSuchFieldException {
        assertThat(field(SubmissionState.class, "hearingDay")).isEqualTo(LocalDate.class);
        assertThat(field(Draft.class, "updatedAt")).isEqualTo(Instant.class);
    }

    @Test
    void responses_should_have_expected_fields() {
        assertThat(VersionCreated.class).hasDeclaredFields("submissionId", "version", "notificationStatus");
        assertThat(Arrays.stream(VersionCreated.class.getDeclaredFields()).map(Field::getName))
                .doesNotContain("copyLink");
        assertThat(HearingSendStatus.class).hasDeclaredFields("hearingId", "hearingDay", "notificationStatus",
                "latestVersion", "lastReceivedVersion");
        assertThat(names(CourtListSendStatusEntry.class)).contains("notificationStatus")
                .doesNotContain("outcome", "submissionId");
        assertThat(VersionSummary.class).hasDeclaredFields("notificationStatus", "sentAt", "failedAt");
        assertThat(names(VersionDetail.class)).contains("totalVersions", "latestSubmittedAt")
                .doesNotContain("previousVersion", "nextVersion", "latestVersion", "outcome",
                        "comparedWithVersion");
        assertThat(RulesProblem.class).hasDeclaredFields("code", "errors");
        assertThat(NotificationStatus.values()).extracting(Enum::name)
                .containsExactly("SENDING", "SENT", "FAILED_TO_SEND", "NOT_EMAILED_NO_INBOX");
    }

    private static java.util.List<String> names(Class<?> type) {
        return Arrays.stream(type.getDeclaredFields()).map(Field::getName).toList();
    }

    private static Class<?> field(Class<?> type, String name) throws NoSuchFieldException {
        Field f = type.getDeclaredField(name);
        return f.getType();
    }
}
