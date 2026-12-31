# Records, Lombok, Validation, and Mapping

A DTO is a contract, not a mandatory class per layer. Separate representations only where a real difference exists: writable/validated input, sensitive or computed output, foreign wire names/units/codes. GraphQL and REST are parallel adapters, not a chain. Naming: [project-structure.md](project-structure.md#naming).

Keep desired and observed values distinct: mapping a command into an observed snapshot falsely claims the remote change succeeded.

## Records

```java
@Builder
public record Order(
        @NonNull String orderId,
        String customerId,
        List<String> lineIds,
        @With EOrderStatus status) {

    public Order {
        lineIds = List.copyOf(lineIds);
    }

    public static Order empty(String orderId) {
        return new Order(orderId, null, List.of(), EOrderStatus.UNKNOWN);
    }

    public boolean belongsTo(String customerId) {
        return Objects.equals(this.customerId, customerId);
    }
}
```

- Records are **shallowly immutable**: copy every collection component with `List.copyOf`/`Map.copyOf` (rejects nulls: a deliberate policy). No arrays or mutable element types; arrays break equality.
- Put domain predicates and factories on the record instead of repeating raw expressions.
- Use a class only for owned lifecycle/identity, transitions behind named methods, or a framework constraint (JPA entity).
- Record `toString` prints every component: override with redaction on secret-bearing records.
- Jackson binds records through the canonical constructor. Outbound partial bodies: `@JsonInclude(NON_NULL)`. `@JsonProperty` only when the wire name differs. Test with the application's configured mapper.

## Lombok

| Type | Allowed |
|---|---|
| Spring bean | `@RequiredArgsConstructor`, `@Slf4j` |
| Record | `@Builder` (many/optional components), `@With` (single-component copies), `@NonNull` (null guard, not validation) |
| Anything else | Needs a reason |

- `@RequiredArgsConstructor` takes uninitialized `final` fields only; initialized finals (maps, sinks, locks) are owned state.
- Hand-write the constructor when a parameter needs `@Qualifier` or `@Value("${...}")`; Lombok does not copy those annotations.
- A builder leaves unset components null: `List.copyOf(null)` throws. Require it, or default explicitly when absent means empty.
- Changes spanning several components or encoding a rule: a named method (`withLinesOf(other)`), not chained withers.
- Never `@Data`, `@Setter` on identity/ownership/state, `@AllArgsConstructor` on beans, `@NoArgsConstructor(force = true)`, or Lombok `@Value` on new types. Mind `lombok.Value` vs Spring `@Value` imports.
- Secret-bearing classes: `@ToString(onlyExplicitlyIncluded = true)`.

## Bean Validation

| Value | Constraint | Note |
|---|---|---|
| Required text/ID | `@RequiredId` or `@NotBlank`, optionally `@Size` | `@NotNull` is redundant |
| Required enum/object | `@NotNull` | `@NotBlank` is only for strings |
| Number/range | `@Min`/`@Max`, `@Positive` | Wrappers need `@NotNull` if required |
| Collection | `@NotEmpty` or `@NotNull @Size` | Elements: `List<@NotNull @Valid X>` |
| Nested object | `@NotNull @Valid` | `@Valid` alone skips null |
| Duration | `@AssertTrue` check | `@Positive Duration` is unsupported |

- Wrappers (`Integer`) when absence matters. Bounds shared with domain code are constants: `@Max(MAX_VOLUME)`.
- **Controllers:** `@Argument @Valid` / `@RequestBody @Valid`. Spring 6.1+ validates controller methods itself: no `@Validated` on controllers.
- **Services, repositories, clients:** class-level `@Validated` + parameter constraints. This guards jobs and listeners too. Only runs through the Spring proxy (not self-invocation or `new`).
- Annotations never run on `new Record(...)`: non-negotiable invariants also go in the compact constructor.
- Validators are local, stateless, side-effect-free; existence, uniqueness and ownership belong to the service. Validation is not authorization.

Shared composed constraint, defined once in `annotations/`:

```java
@Documented
@NotBlank
@Constraint(validatedBy = {})
@ReportAsSingleViolation
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE,
        ElementType.TYPE_USE, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiredId {
    String message() default "ID is required";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

Cross-field rule: a class-level constraint + validator next to the DTO, reading named record predicates; return `true` for null (requiredness belongs to `@NotNull`); `disableDefaultConstraintViolation()` + one violation per problem.

```java
public class DeliveryInputValidator implements ConstraintValidator<ValidDeliveryInput, DeliveryInputDto> {

    @Override
    public boolean isValid(DeliveryInputDto input, ConstraintValidatorContext context) {
        if (input == null || input.mode() == null || input.isPickup() || input.hasCompleteAddress()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("DELIVERY mode requires a complete address")
                .addConstraintViolation();
        return false;
    }
}
```

Error mapping: [errors.md](errors.md#validation-errors). Tests: [testing.md](testing.md#validation).

## MapStruct

A few straightforward fields: a constructor call or static factory. Repeated, nested or multi-source conversions: one MapStruct mapper per feature in `feature/<name>/mapper`. The `unmappedTargetPolicy=ERROR` compiler argument is set once ([config.md](config.md#dependencies-and-annotation-processors)).

```java
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface OrderMapper {

    @Mapping(target = "status", ignore = true) // set by the service after confirmation
    @Mapping(target = "lineIds", source = "response.lines")
    Order toOrder(String orderId, OrderResponse response);

    @Mapping(target = "orderStatus", source = "status")
    OrderGql toGql(Order order);

    default OrderLineGql toLineGql(OrderLine line) {
        return new OrderLineGql(line.id(), line.quantity());
    }
}
```

- Every unpopulated target is an explicit `ignore = true` with an obvious or commented reason.
- Multi-source methods add caller context instead of post-mapping mutation.
- Prefer a typed `default` method or `@Named` (`org.mapstruct.Named` + `qualifiedByName`) over `expression = "java(...)"`.
- External codes → enums through a named factory on the enum (`EOrderStatus.fromCode(int)`) that throws on unknown values; never a permissive default.
- Mappers are deterministic and I/O-free; a complicated mapper is a domain operation in disguise.
- Strict targets do not hide same-name sensitive fields: restricted outputs get a restricted type.
- Null handling differs for custom/multi-source methods: inspect generated code. Do not normalize null to empty when null means "not observed". Custom `default` methods handle null input explicitly. Never edit generated `*MapperImpl`.

## Partial updates

Decide first: full replace, patch (omitted = unchanged, null = clear), or domain transition.

- Nullable components collapse omitted and null; use `ArgumentValue<T>` (GraphQL) or another presence-aware type.
- Immutable records: build a replacement with `@With` or a named copy method. Mutable targets where null means "no change": `@BeanMapping(nullValuePropertyMappingStrategy = IGNORE)` with `@MappingTarget` (cannot clear).
- A patch never overwrites identity, ownership, permissions, server timestamps or confirmed state; validate the resulting object.

## Verify

- Test only mappers with logic (conversions, defaults, qualifiers, multi-source, enum codes): `Mappers.getMapper(X.class)`, assert the whole result with record equality, cover nulls, empty collections and the unknown-code failure.
- Test compact-constructor validation, builder defaults, defensive copies and redaction; never generated getters/`equals`.
- Exercise real binding for omitted vs null.
