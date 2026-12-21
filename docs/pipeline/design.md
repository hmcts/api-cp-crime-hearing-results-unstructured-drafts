# Design: Crime Hearing Results Unstructured Drafts API (CRA-451)

## Summary
A new internal `api-cp-*` spec library (OpenAPI 3.1.0) for the unstructured drafts service. It is the contract between the hearing UI and `service-cp-crime-hearing-results-unstructured-drafts`, and is the source of truth over LLD section 3 (Confluence 401737745). The LLD was brought into line with this spec in version 12; the two are kept in sync.

## Pattern
New `api-cp-*` spec library (Path A). Rejected: putting the contract in the service repo, which would let the implementation lead the contract.

## API surface
Nine operations under the context path `/unstructured-drafts`, grouped by what they work on. Each tag gives one generated interface. Each operation carries `x-action` (the action name the ActionHeaderFilter derives from method and path) and `x-permission`.

| Tag | Generated interface | Operations | Permission |
|---|---|---|---|
| `submission` | `SubmissionApi` | `getSubmission`, `saveDraft`, `discardDraftChanges`, `getSubmissionById` | Send results to admin (CPR) |
| `versions` | `VersionsApi` | `submitVersion`, `getVersions`, `getVersion` | Send results to admin (CPR) |
| `send-status` | `SendStatusApi` | `getHearingSendStatus`, `getCourtListSendStatus` | Any identified user (hearing access applies) |

The permission name is the one held in usersgroups and is quoted as it is; operation, path and schema names do not refer to the CPR tool.

- **One tree** (`cases` → `ResultCase` → `ResultDefendant` → `ResultOffence`; `applications` → `ResultApplication` → `ResultOffence`, held directly on the draft and the version) for the draft, the save and submit body (`DraftContent`) and the version. Server-only fields are `readOnly` and ignored in requests. An application is resulted through its own `text`, and may have no cloned offences.
- **Users** are referred to by user ID only: `updatedBy` (the last user to save the draft) and `submittedBy` (the user who submitted a version). They are separate because a draft and a version are different records and can be touched by different users.
- **No links in payloads:** the UI builds the Copy link from the hearing ID and submission ID.
- **Errors:** RFC 9457 `application/problem+json` with `code` (a documented string). 422 is `RulesProblem` with `code` RULES_FAILED and `errors[]` (code, field, message). 409 is `ConflictProblem` (DRAFT_CHANGED with `updatedBy`/`updatedAt`, or SEND_IN_PROGRESS).
- **Concurrency:** ETag `"<draftVersion>"` on state responses; If-Match required on save, discard, submit; missing is 428, stale is 409 DRAFT_CHANGED.
- **No pagination:** versions list (one sitting day) and court-list send status (one court list, problem rows only).
- **Headers:** `CJSCPPUID` (required, user ID) and `CPPCLIENTCORRELATIONID` (optional) as header parameters. No vendor media types, no OAuth 2 bearer, no `security` block; `servers` is the relative `/`.

## Schema rules and what enforces them
| Rule | Schema | Generated code enforces? |
|---|---|---|
| Each case has at least one defendant | `minItems` | Yes |
| Each case has at least one **selected** defendant | `contains` | No: service must check (400) |
| Selected defendant has offences; unselected has none | `if/then/else` | No: service must check (400) |
| Draft has at least one case or application | `if/then` | No: service must check (400) |
| Offence number and title, application title present | `required` | Yes |
| Reason for use, priority, announced time, text length | none (422 rules) | Service (422) |

Array and string bounds (`maxItems`, `maxLength`) are generous guards against malformed requests, not business limits.

## Decisions recorded in the LLD (v12)
1. `submittedBy`, `updatedBy` are user UUIDs; no names stored or returned (Q8).
2. Errors are problem+json with `errors[]` on 422 (Q16).
3. Submit body has no `draftVersion`; If-Match only (Q5).
4. Submit returns 201 Created with `Location` and the body `{ submissionId, version, notificationStatus }` (Q7). 201, not 202, because the version is stored and locked before the response; only the email is sent afterwards.
5. `number` and `title` required on offences, and `title` on applications, in the draft and on submit; missing is 400 (Q11a).
6. No ITEM_DETAILS_REQUIRED or DEFENDANT_REQUIRED codes; tree rules are 400 (Q11).
7. Hearing send status is `{ status, latestVersion, lastReceivedVersion }` (Q13), at `/hearings/{hearingId}/{hearingDay}/send-status`.
8. Court-list send status at `/send-status` returns only FAILED_TO_SEND and NOT_EMAILED_NO_INBOX hearings (Q12).
9. 401, 406, 500, 502 and 503 on every operation; 415 and 428 where a body or If-Match is taken.
10. `VersionDetail.otherSubmissionDays` and the `previous` object. Which version a submission is compared against has not been decided, so the contract has no field naming it.
11. Reason for use (CRA-485): requests carry the code only, as a string, because the list is held in reference data; submitted versions add the wording, stored when the version is submitted; the draft returns the code only. `previousReasonForUse` and its text are returned on a version when the reason changed. Codes REASON_REQUIRED (save and submit) and REASON_INVALID.
12. One hearing per submission: cases from other hearings in the same list are out of scope, so the tree has no hearing level and no `origin`; the hearing is the one in the path.
13. No selection lock: defendants can be selected or unselected at any time, including when amending a submission, so there is no CASE_SELECTION_LOCKED, `caseSelectionLocked`, `canChangeCaseSelection` or `canUnselect`.
14. Two statuses, as stored: `submissionStatus` (NOT_STARTED, DRAFT, SUBMITTED) for the submission lifecycle and `notificationStatus` on `latestVersion` for the email (not repeated at the top level). One merged `state` hid a failed or sending email while a draft was being updated.
15. Links name the day, not the submission: `…/send-to-admin/{hearingDay}/versions/{n}` and `…/send-to-admin/{hearingDay}`, so there is no submission lookup endpoint. A version's email outcome is `notificationStatus`, the same name as on the state; `outcome` stays only on `lastSendOutcome` and the send-status responses.
16. One name for the email status: `notificationStatus`, with the schema `NotificationStatus`, on the state, every version, the submit response and both send-status responses. A hearing with nothing submitted has no `notificationStatus`, so there is no separate send-status enum.
17. No derivable fields. The state has a top-level `submissionId` and `latestVersion` (with `sentAt` and `failedAt`), and no `submission`, `lastSendOutcome` or `rules.mode` (mode follows from `submissionStatus` and `basedOnVersion`). `VersionDetail` is `VersionSummary` plus the content; previous and next follow from `version` and `totalVersions`; earlier values sit in one `previous` object. `hasUnsubmittedChanges` stays, because a draft saved while updating can equal the version it started from.
18. Cancel while updating is `DELETE …/submission/draft`; the operation and action keep their names.
19. No `copyLink` in any payload; fields with no value are absent (`@JsonInclude(NON_NULL)`).

## Template changes
- `gradle/openapi.gradle`: packages `uk.gov.hmcts.cp.unstructureddrafts.openapi.{api,model}` and `@JsonInclude(NON_NULL)`.
- Template `docs/*` and `schema/deleteme.md` removed; README rewritten; CODEOWNERS `@hmcts/cp-court-hearing`.

## Verification
- `./gradlew clean build` on Temurin 25: generation, compile and `OpenApiObjectsTest` pass.
- Every example (92 checks) validates against its schema with a JSON Schema 2020-12 validator, all examples used, plus 10 positive and negative checks of the tree rules.
- Spectral (CI ruleset): 0 errors, 0 warnings. Disallowed-domain check clean.
- Stage 3 review: see [spec-review.md](./spec-review.md).

## Risks
1. The rules the generator does not enforce must be hand-checked in the service; if missed, a bad tree reaches business logic. Mitigation: service requirement and test.
2. SIT checks still open: application-only hearings, applications with no cloned offences, empty offence wording (TC-5).
3. Enum growth breaks strict generated Java clients; mitigated by the stated tolerance rule (only the UI calls today).

## Next step
- [x] Stage 3: `openapi-spec-reviewer` on the spec ([spec-review.md](./spec-review.md)).
- [ ] Create the GitHub repo, push the branch and open the PR (each with approval).
