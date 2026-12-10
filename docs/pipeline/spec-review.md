# Stage 3: OpenAPI spec review (CRA-451)

Spec: Crime Hearing Results Unstructured Drafts API, `info.version` 0.0.0, OpenAPI 3.1.0. Reviewed 2026-12-09 with `openapi-spec-reviewer` (four lenses) and Spectral (the CI ruleset).

Outcome column: **Fixed** (changed in the spec), **Accepted** (a deliberate team or platform decision, no change), **Decision** (needs the team's call).

## Lens 1: Data sharing policy
| Severity | Location | Issue | Outcome |
|---|---|---|---|
| Critical | `info.description` | No lawful-basis statement (UK GDPR / DPA 2018) | Fixed: required wording added |
| Warning | `ResultOffence`, `ResultApplication`, `ResultDefendant.name`, `ResultCase.caseUrn` | Personal-data fields did not name their data category | Fixed: each names its category; result text marked OFFICIAL-SENSITIVE, may hold special category data |
| Warning | `getSubmission`, `saveDraft`, `discardDraftChanges`, `getVersion` | Operations returning OFFICIAL-SENSITIVE data did not say so or name the access needed | Fixed: statement added, naming the permission (there are no OAuth scopes) and the Article 9 basis |
| Warning | all operations | `X-Correlation-Id` not declared; the platform header `CPPCLIENTCORRELATIONID` is declared, optional | Accepted: platform convention |
| Info | path parameters | IDs use `format: uuid`, not a `pattern` | Accepted: equivalent, and generates `UUID` |

## Lens 2: Infrastructure SLA
| Severity | Location | Issue | Outcome |
|---|---|---|---|
| Warning | all operations | No 429 or `X-RateLimit-*` headers | Accepted: internal, not behind APIM; no rate limiter on the path |
| Warning | all operations | No 504 declared | Accepted: a 504 would come from the ingress, not the service; 503 with Retry-After is declared |
| Warning | `getVersions`, `getCourtListSendStatus` | Collections not paged | Accepted (Q6): one sitting day, and one court list's problem rows |

## Lens 3: HMCTS API standards
| Severity | Location | Issue | Outcome |
|---|---|---|---|
| Warning | 56 schema properties | No `description` | Fixed: all properties described |
| Warning | `discardDraftChanges` (DELETE) | Returns 200 with the state, not 204 | Accepted (decided 2026-12-09): keep 200; the reason is in the operation description |
| Warning | `info.contact` | No team email | Accepted (decided 2026-12-10): `info.contact` is not maintained; the GitHub link is enough |
| Info | `info.version` | 0.0.0 | Accepted: the artefact version comes from the release tag |
| Info | path parameters | camelCase, not snake_case | Accepted: matches hearing's paths and platform specs |
| Info | media types | No vendor media-type versioning | Accepted (Q3) |
| Info | root | No `servers` (also Spectral's one warning) | Fixed: `servers: [{url: /}]`; relative, so the generated base path stays empty |

## Lens 4: Security standards
| Severity | Location | Issue | Outcome |
|---|---|---|---|
| Critical | `components.securitySchemes` | None declared | Accepted (Q3): internal; the gateway sets `CJSCPPUID` from the user's session; authorisation by permission rules |
| Critical | operations | No `security` declaration | Accepted, as above |
| Warning | request schemas | Unknown properties allowed | Fixed: `additionalProperties: false` on `DraftContent` and the tree schemas. The service must also reject unknown fields, because generated code does not |
| Warning | responses | `X-Correlation-Id` not a response header | Accepted, as Lens 1 |
| Info | security | No `Ocp-Apim-Subscription-Key` | Accepted: not published through APIM |

## Summary
| Lens | Verdict before | Verdict after fixes | Open Critical / Warning / Info |
|---|---|---|---|
| Data sharing | FAIL | PASS | 0 / 1 / 1 |
| Infrastructure SLA | PASS | PASS | 0 / 3 / 0 |
| API standards | PASS | PASS | 0 / 2 / 3 |
| Security | FAIL | FAIL (accepted) | 2 / 1 / 1 |

Score: 31 / 100 before fixes; 54 / 100 after. Everything left is an accepted decision.

Compared with the other `api-cp-*` contracts: the internal ones called by a Common Platform UI (bulk resulting, hearing results validator, case document knowledge) declare no security scheme; the internal hearing-results ones use `CJSCPPUID` and `CPPCLIENTCORRELATIONID`; scheme-protected contracts and `X-Correlation-Id` are those published through APIM.

## Other checks
- Spectral (CI ruleset): 0 errors, 0 warnings.
- Disallowed internal domains: none.
- Examples: 92 example checks plus 10 tree-rule checks pass (JSON Schema 2020-12).
- `./gradlew clean build` on Temurin 25: pass.
- `json-lint` job: needed `src/main/resources/openapi/schema/.gitkeep`, otherwise `find` fails on the missing folder.
