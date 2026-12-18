# Requirements: Crime Hearing Results Unstructured Drafts API

Jira: CRA-451 (epic CRA-216). Owning GitHub team: `cp-court-hearing` (validated, 10 members).

Source: CPR Tool Replacement – Low-Level Design (Confluence 401737745; v11 at the start, v12 after the spec decisions, 9 December 2026), sections 3.1–3.6 and 4.1–4.9. Epic CRA-216, stories CRA-421 to CRA-429 and CRA-450.

## Pipeline path
**Path A — api-cp-* spec work.** There is no contract yet; `service-cp-crime-hearing-results-unstructured-drafts` cannot start until this spec is published.

## Context
Magistrates' legal advisers type free-text results per offence and application for one hearing sitting day, then send them to the courthouse admin inbox as numbered versions. This API is the contract between the hearing UI and the new service. It is internal: it is not registered in the AMP catalogue and is not exposed through APIM.

## Actors
| Actor | Description |
|---|---|
| Legal adviser | Hearing UI user with the "Send results to admin (CPR)" permission: loads, saves, cancels and submits the day's draft |
| Court admin | Hearing UI user with the same permission: opens a version from the email link and reads Submission history |
| Any hearing user | Hearing UI user who can open the hearing: sees the hearing send status and the "failed to send" and "not emailed" flags on My hearing list |
| Hearing UI | The only caller. Sends `CJSCPPUID` (set by the gateway from the user's session) and optionally `CPPCLIENTCORRELATIONID` on every request |

## Functional requirements
| ID | Requirement | Priority |
|---|---|---|
| FR-001 | Return the submission state for one hearing sitting day: submission status, draft tree, submission ID, latest version (with its notification status), rules; with an ETag of the draft version | Must |
| FR-002 | Replace the day's draft whole (conditional on If-Match), checking it against the hearing | Must |
| FR-003 | Discard unsaved changes made while updating, returning to the last version sent | Must |
| FR-004 | Submit the draft as a new numbered version; validate before accepting; return 201 with Location | Must |
| FR-005 | List the day's versions, newest first | Must |
| FR-006 | Return one version as sent, with change labels, "n of total", previous/next and the latest version's number and time | Must |
| FR-007 | Withdrawn: links name the hearing and sitting day, so no lookup is needed | — |
| FR-008 | Return the send status of a hearing for a sitting day: whether a submitted version includes it, and the outcome | Must |
| FR-009 | Return the hearings on a court list (courthouse, date, optional room) that failed to send or were not emailed | Must |
| FR-010 | Use one error shape with stable machine-readable codes and, for 422, every failing field together (shape: open question 16) | Must |
| FR-011 | Refuse vendor (`application/vnd.*`) media types: 415 in Content-Type, 406 in Accept | Must |

## API surface (Path A only)
Base path `/unstructured-drafts`. All bodies `application/json`. All new (no breaking change).

| Method | Path | Action name | Permission | Purpose |
|---|---|---|---|---|
| GET | `/hearings/{hearingId}/{hearingDay}/submission` | `unstructured-drafts.get-submission` | CPR | FR-001 |
| PUT | `/hearings/{hearingId}/{hearingDay}/submission/draft` | `unstructured-drafts.save-draft` | CPR | FR-002 |
| DELETE | `/hearings/{hearingId}/{hearingDay}/submission/draft` | `unstructured-drafts.discard-draft-changes` | CPR | FR-003 |
| POST | `/hearings/{hearingId}/{hearingDay}/submission/versions` | `unstructured-drafts.submit-version` | CPR | FR-004 |
| GET | `/hearings/{hearingId}/{hearingDay}/submission/versions` | `unstructured-drafts.get-versions` | CPR | FR-005 |
| GET | `/hearings/{hearingId}/{hearingDay}/submission/versions/{version}` | `unstructured-drafts.get-version` | CPR | FR-006 |
| GET | `/hearings/{hearingId}/{hearingDay}/send-status` | `unstructured-drafts.get-hearing-send-status` | Any user | FR-008 |
| GET | `/send-status?courtCentreId=&date=&roomId=` | `unstructured-drafts.get-court-list-send-status` | Any user | FR-009 |

"CPR" = usersgroups permission "Send results to admin (CPR)". Action names are set by the service's ActionHeaderFilter from method + path; they are documented in the spec (as an `x-` extension) but are not a request field.

Pagination: the versions list is bounded by submissions for one sitting day (expected single figures), and the court-list send status by one court list. Proposed: no pagination (open question 6).

### Field data classification
| Field(s) | Classification | Notes |
|---|---|---|
| hearingId, caseId, defendantId (the defendant's ID on the case), subjectDefendantId (master defendant ID), offenceId, applicationId, submissionId, userId | Internal identifier | UUIDs |
| caseUrn | Case data | OFFICIAL-SENSITIVE |
| defendant `name` | PII | OFFICIAL-SENSITIVE |
| offence/application `title`, `wording`, `text`, `previousText` | Case data, may contain PII | Free text; never logged |
| `updatedBy`, `submittedBy` | Internal identifier | User UUID only. Names are never stored or returned; the UI looks them up if needed |
| `sentTo` (admin inbox) | Organisational mailbox | The inbox email address (Q9) |
| `reasonForUse`, `reasonForUseText` and their `previous...` fields | Operational | Code and wording from reference data |
| submissionStatus, notificationStatus (on the state and each version), priority, outcome (send status), changeType, times, versions | Operational | |

## Non-functional requirements
| ID | Category | Requirement | Threshold |
|---|---|---|---|
| NFR-001 | Performance | Calls that depend on hearing return 503 HEARING_UNAVAILABLE when hearing does not answer in time | Status call timeout about 5 s (LLD 4.5) |
| NFR-002 | Security | No PII in spec examples or logs; examples use synthetic values | Zero tolerance |
| NFR-003 | Data sharing | Personal-data fields say so in their descriptions; the contract states no protective marking (decided on review) | All response models |
| NFR-004 | Security | `CJSCPPUID` header on every request (401 UNAUTHENTICATED when missing or not a user ID); access refused with 403 that reveals nothing. No OAuth 2 bearer, no APIM subscription key | All operations |
| NFR-005 | Concurrency | Optimistic concurrency via ETag / If-Match on draft version | Save, cancel, submit |
| NFR-006 | Availability | Emergency switch off returns 503 SUBMISSIONS_DISABLED | Save, submit |
| NFR-007 | Size | Result text limit about 10,000 characters, enforced as 422 TEXT_TOO_LONG (not a schema maxLength) | Per offence/application |

## Acceptance criteria
### FR-001 — Load submission state
- AC-001: Given a day with no saved draft, when GET `.../submission`, then 200 with `submissionStatus` NOT_STARTED, no `latestVersion` and an empty draft (never 404).
- AC-001A: Given version 1 failed to send and the user has started an update, when GET `.../submission`, then 200 with `submissionStatus` DRAFT and `latestVersion.notificationStatus` FAILED_TO_SEND.
- AC-002: Given a saved draft at draftVersion 6, when GET `.../submission`, then 200 with header `ETag: "6"` and `draft.draftVersion` 6.
- AC-003: Given a user without the permission or hearing access, when GET `.../submission`, then 403 with no hearing details in the body.
- AC-004: Given hearing does not answer in time, when GET `.../submission`, then 503 with code HEARING_UNAVAILABLE.

### FR-002 — Save draft
- AC-005: Given `If-Match: "6"` matches, when PUT `.../submission/draft` with the whole tree, then 200 with the full state and draftVersion 7.
- AC-006: Given another user saved after load, when PUT with a stale If-Match, then 409 with code DRAFT_CHANGED and who/when.
- AC-007: Given the hearing no longer sits on the day, when PUT, then 422 HEARING_DAY_NOT_FOUND.
- AC-008: Given version 1 exists for the day, when PUT selects or unselects defendants, then 200: there is no selection lock, and the next version shows who was added or removed.
- AC-026: Given no reason for use, when PUT, then 422 with code REASON_REQUIRED, field `reasonForUse` (CRA-485).
- AC-027: Given a saved reason for use that has since been retired in reference data, when PUT sends the same reason, then 200; when PUT sends a different reason that is not valid today, then 422 REASON_INVALID.
- AC-009: Given a body that is not valid JSON or breaks the schema, when PUT, then 400.

### FR-003 — Cancel changes
- AC-010: Given a draft row while UPDATING, when DELETE `.../submission/draft` with matching If-Match, then 200 with the state built from the last version, `submissionStatus` SUBMITTED and `canEdit` false.
- AC-011: Given a stale If-Match, when DELETE, then 409 DRAFT_CHANGED.

### FR-004 — Submit version
- AC-012: Given a valid draft, when POST `.../submission/versions`, then 201 with `Location: .../submission/versions/{n}`.
- AC-013: Given no priority, when POST, then 422 with code PRIORITY_REQUIRED, field `priority`; all rule failures are returned together.
- AC-014: Given URGENT with no time, when POST, then 422 ANNOUNCED_TIME_REQUIRED, field `announcedTime`.
- AC-028: Given no reason for use, when POST, then 422 REASON_REQUIRED; given a reason not valid in reference data today, including one retired since it was saved, then 422 REASON_INVALID.
- AC-015: Given the latest version is within its 5-minute send window, when POST, then 409 SEND_IN_PROGRESS.
- AC-016: Given nothing changed since the last version admin received, when POST, then 422 NOTHING_TO_SUBMIT.
- AC-017: Given the courthouse has no admin inbox, when POST, then 201 with notificationStatus NOT_EMAILED_NO_INBOX, no error.

### FR-005 / FR-006 — History
- AC-018: Given versions 1–3, when GET `.../submission/versions`, then 200 with versions 3, 2, 1 in that order.
- AC-019: Given version 2 of 3, when GET `.../submission/versions/2`, then 200 with the stored tree, `totalVersions` 3, previous 1, next 3 and `latestVersion` 3 with its time.
- AC-029: Given the reason for use changed from version 1 to version 2, when GET `.../submission/versions/2`, then 200 with `reasonForUse`, `reasonForUseText`, `previousReasonForUse` and `previousReasonForUseText`; the list returns the reason of each version.
- AC-020: Given version 9 does not exist, when GET `.../submission/versions/9`, then 404.

### FR-007 — Resolve submission (withdrawn)
- Withdrawn: the email and Copy link carry the hearing ID and sitting day (`…/send-to-admin/{hearingDay}/versions/{n}`), so the UI selects the day directly. `GET /submissions/{submissionId}` and SUBMISSION_NOT_FOUND are removed.

### FR-008 — Hearing send status
- AC-022: Given version 2 for the day lists the hearing and was sent, when GET `.../send-status`, then 200 with `notificationStatus` SENT, `latestVersion` 2 and `lastReceivedVersion` 2; given nothing submitted for the day, then no `notificationStatus` and no version fields.

### FR-009 — Court-list send status for My hearing list
- AC-023: Given a court list with one failed submission, when GET `/send-status?courtCentreId=&date=`, then 200 listing that hearing with outcome FAILED_TO_SEND and failedAt.
- AC-024: Given `date` missing or not an ISO date, when GET, then 400.

### FR-011 — Media types
- AC-025: Given `Content-Type: application/vnd.x+json`, when PUT or POST, then 415. Given `Accept: application/vnd.x+json`, when any call, then 406.

## Constraints
- Contract-first: `service-cp-*` work must not start until this artefact is published.
- No internal HMCTS domains in the spec (CI rejects cjscp.org.uk, service.gov.uk, justice.gov.uk, hmcts.net, ejudiciary.net).
- Plain `application/json`; no vendor media-type versioning header and no OAuth 2 bearer (team decision). Versioning is SemVer on the published artefact only.
- Business-rule failures are 422 and must not be enforced in the schema (no `required` priority or reason for use, no `maxLength` on text), otherwise they would surface as 400 (LLD 3.5).
- Internal only: not registered in the AMP catalogue, not exposed through APIM.

## Out of scope
- MI endpoint: route undecided (TC-4); no MI operation in v1.
- Email sending, reply-queue handling and the 5-minute window check (service behaviour, not contract).
- Candidate hearings for "add a case" (UI calls hearing directly).
- Automatic saving (FE-1).
- Explicit `displayOrder` (only if the UI shows data by case).

## Status
Approved 2026-12-09 (stage 1 gate), with the proposals below accepted.

## Resolved
- Q1 Owning team: `cp-court-hearing` (changed from `resulting-domain-team` on review).
- Q2 Jira: CRA-451 (branch `feature/CRA-451-unstructured-drafts-api`, PR title `[CRA-451] ...`).
- Q3 No vnd media-type header and no OAuth 2 bearer; CJSCPPUID and CPPCLIENTCORRELATIONID are header parameters; no `security` block.
- Q8 `submittedBy` and `updatedBy` are user UUIDs only; names are never stored or returned.
- Q9 `sentTo` on the version page is the admin inbox email address.
- Q15 Error codes are a documented string, not a closed enum.
- Q19 Version outcome is a string enum `EmailOutcome` (SENDING, SENT, FAILED_TO_SEND, NOT_EMAILED_NO_INBOX), shared by every response that shows an outcome. The spec states clients must tolerate values added later; no generator change and no ADR.
- Q14 Missing or invalid `CJSCPPUID` is 401 UNAUTHENTICATED.

## Open questions
(Each has a proposed answer; approving the requirements accepts the proposals.)

4. ETag/If-Match format: proposed strong ETag `"<draftVersion>"`, `"0"` before the first save. Missing If-Match on save/cancel/submit: proposed 428 PRECONDITION_REQUIRED.
5. Submit body carries `draftVersion` (LLD 3.6) as well as If-Match. Proposed: If-Match is authoritative; drop `draftVersion` from the body.
6. Pagination on versions list and court-list send status: proposed none (bounded collections).
7. Body for the submit response: LLD gives only Location. Proposed `{ submissionId, version, emailStatus }`: the inbox is looked up before the response (LLD 4.3 step 6), so the user learns of NOT_EMAILED_NO_INBOX at once. On review, `copyLink` was removed from all payloads: the UI builds the link from the hearing ID and submission ID.
10. Change labels: `changeType` (ADDED, AMENDED, REMOVED, UNCHANGED) is only about the free-text entry on an offence or application. Cases from other hearings are out of scope, so there is no "Added case" label.
11. Unnamed codes. (a) Missing number/title on submit is a UI defect, so 400 via the submit schema (offence number and title, application title required; wording optional); no ITEM_DETAILS_REQUIRED. (b) Structure rules as schema (400), no DEFENDANT_REQUIRED: hearings[] min 1; each hearing has at least one case or application; each case has at least one selected defendant; a selected defendant has at least one offence; application offences may be empty. Only minItems is enforced by generated code; `contains`, `anyOf` and `if/then` rules must be checked by the service. Offences are not selectable: every offence of a selected defendant is included, empty text means nothing entered. To check on SIT: application-only hearings, applications with no cloned offences, offences with empty wording.
12. Court-list send status (`/send-status`): proposed only hearings whose latest version for the day is FAILED_TO_SEND or NOT_EMAILED_NO_INBOX, each with its `outcome`; no pagination (one courthouse, one date). PO to word a "not emailed: no admin inbox" flag (CRA-424 AC5 covers only failed).
13. Hearing send status (`.../send-status`, renamed from the CPR flag on review): proposed `{ status, latestVersion, lastReceivedVersion }` where `status` is the outcome of the latest version for the day that includes the hearing, or NOT_SUBMITTED; `lastReceivedVersion` is the latest SENT or NOT_EMAILED_NO_INBOX version. PO to word the flag per status.
16. Error shape: platform APIs use RFC 9457 `application/problem+json` with a `code`; the LLD used `{ "errors": [ { code, field, message } ] }` so a 422 can carry every failing field. Proposed: problem+json with `code`, plus an `errors[]` extension (code, field, message) on 422.
17. OpenAPI version: 3.1.0, as the brief and the API standards say.
18. 502 DEPENDENCY_FAILED when hearing, usersgroups or reference data answer with an error, alongside 503 HEARING_UNAVAILABLE for timeouts. Proposed: yes.

## Review changes (2026-12-09)
Agreed on review and recorded in LLD v12: owning team `cp-court-hearing`; no reference to the CPR tool in operation, path or schema names (send-status renames); three interfaces (`SubmissionApi`, `VersionsApi`, `SendStatusApi`); `copyLink` removed; `updatedBy` and `submittedBy` kept as separate user IDs; number and title required in drafts and on submit. Later, recorded in LLD v14: submit returns 201 Created with `Location` (not 202), because the version is stored and locked before the response. Submit does not read usersgroups (LLD v15): the email step reads the submitter's name and email at send time. The submit response schema is `VersionCreated`.
