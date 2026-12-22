# How to add a new endpoint

The API is code-first. Add a hand-written controller and DTO classes; Springdoc generates the OpenAPI specification at runtime.

## Controller

For a CAS-specific endpoint, prefer the per-service controller meta-annotation, such as `@Cas1Controller`, `@Cas2Controller`, or `@Cas3Controller`. Add a class-level `@Tag` and map the method with `@GetMapping`, `@PostMapping`, `@PatchMapping`, `@PutMapping`, or `@DeleteMapping`.

Controllers should:

- enforce endpoint access through `Cas1UserAccessService`, `UserAccessService`, or the relevant service
- get the current user with `userService.getUserForRequest()` when required
- call the service
- unwrap `CasResult` values with `extractEntityFromCasResult()` or `ensureEntityFromCasResultIsSuccess()`
- transform entities to DTOs
- return an appropriate `ResponseEntity`

Use the implementation style in existing controllers under `src/main/kotlin/uk/gov/justice/digital/hmpps/approvedpremisesapi/cas1/controller/`, `cas2/controller/`, or `cas3/controller/`.

## Request and response models

Put new models in the relevant `casx/dto` package and suffix them with `Dto`, for example `Cas1ExampleRequestDto` or `Cas1ExampleResponseDto`.

Do not return native container types directly. Wrap collections in a named response DTO.

## Authorisation

External controllers under `controller/external/` may use `@PreAuthorize`. Internal controllers enforce permissions in code and must have AuthTest coverage.

The endpoint security configuration must not be used as the default mechanism for new internal endpoints. Add authentication and permission tests for:

- `401` without a JWT
- `403` when the caller lacks the required permission or role
- the success response
- relevant `400`, `404`, `409`, or other expected error responses
