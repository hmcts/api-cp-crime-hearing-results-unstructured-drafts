# api-cp-crime-hearing-results-unstructured-drafts

OpenAPI contract for the Common Platform unstructured drafts service
(`service-cp-crime-hearing-results-unstructured-drafts`, CRA-216 "CPR tool replacement – Magistrates").
Magistrates' legal advisers type free-text results per offence and application for one hearing sitting
day, save them as a draft, and send them to the courthouse admin inbox as numbered versions.

This contract is internal: the only caller is the hearing UI. It is not published to the API catalogue
or exposed through API Management.

The build generates Spring interfaces and models from the specification and publishes them as a jar:

| Generated | Package |
|---|---|
| API interfaces | `uk.gov.hmcts.cp.unstructureddrafts.openapi.api` |
| Models | `uk.gov.hmcts.cp.unstructureddrafts.openapi.model` |

## Endpoints

Paths are relative to the service context path (`/unstructured-drafts`).

| Method | Path | Purpose |
|---|---|---|
| GET | `/hearings/{hearingId}/{hearingDay}/submission` | Load the day's submission state, with the draft version as ETag |
| PUT | `/hearings/{hearingId}/{hearingDay}/submission/draft` | Save the whole draft (If-Match) |
| DELETE | `/hearings/{hearingId}/{hearingDay}/submission/draft/changes` | Discard changes made while updating (If-Match) |
| POST | `/hearings/{hearingId}/{hearingDay}/submission/versions` | Submit the draft as a new version; 202 with Location (If-Match) |
| GET | `/hearings/{hearingId}/{hearingDay}/submission/versions` | Submission history, newest first |
| GET | `/hearings/{hearingId}/{hearingDay}/submission/versions/{version}` | One version as sent, with change labels |
| GET | `/submissions/{submissionId}` | Resolve an email link to its hearing and sitting day |
| GET | `/hearings/{hearingId}/{hearingDay}/send-status` | Whether results for a hearing were sent to admin, and how the send went |
| GET | `/send-status?courtCentreId=&date=&roomId=` | Hearings on a court list that failed to send or were not emailed |

Every call needs the `CJSCPPUID` header, which the gateway sets from the user's session. Requests and
responses are `application/json`; vendor media types are refused. Errors are RFC 9457 problem details
(`application/problem+json`) with a `code`; a 422 lists every failing business rule in `errors`.

## Build

```bash
./gradlew build
```

The specification is `src/main/resources/openapi/openapi-spec.yml`. Requirements and design notes are
in [`docs/pipeline`](./docs/pipeline).

## Versioning and publishing

SemVer on the published artefact. Pushes to `main` publish a draft artefact; a GitHub release publishes
the release version from the tag. Changes within a major version are additive; enumerations may gain
values, and clients must accept values they do not recognise.

## Ownership

Owned by the GitHub team `cp-court-hearing` (Listing / Hearing, Crime Common Platform).

## New team member setup

Once you are added to `cp-court-hearing`, check that you can push:

```bash
git clone git@github.com:hmcts/api-cp-crime-hearing-results-unstructured-drafts.git
cd api-cp-crime-hearing-results-unstructured-drafts
git checkout -b smoke/access-check
git commit --allow-empty -m "chore: verify push access"
git push -u origin smoke/access-check
git push origin --delete smoke/access-check
```

If the push is refused, check the team's access to the repository and your team membership.

## License

This project is licensed under the [MIT License](LICENSE).
