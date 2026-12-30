# GraphQL

Schema-first Spring for GraphQL. `Order*` and `RequiresPermission` are application types. Subscriptions and `Mono`/`Flux` controllers: also [reactive.md](reactive.md).

## Schema

```text
src/main/resources/graphql/
  queries/queries.graphqls              # the single `type Query`
  mutations/mutations.graphqls          # the single `type Mutation`
  subscriptions/subscriptions.graphqls  # the single `type Subscription`
  types/<Feature>.graphqls              # feature types, inputs, enums
  scalars.graphqls                      # scalar declarations
```

A project that splits roots per feature uses `extend type Query` instead.

```graphql
enum EOrderStatus { OPEN SHIPPED CANCELLED }

input OrderInput {
  status: EOrderStatus!
  note: String
}

type Order {
  id: ID!
  status: EOrderStatus!
  note: String
}

type Query {
  "Current order. Fails with NOT_FOUND when the order does not exist."
  order(orderId: ID!): Order!
}

type Mutation {
  updateOrder(orderId: ID!, input: OrderInput!): Order!
}
```

- Separate `input` and output types even when they look alike. SDL enum values equal Java constants, same `E` name.
- `ID!` binds to `String`. `Int` is 32-bit: use a `Long` scalar for `long`.
- Custom scalars: declared in `scalars.graphqls` **and** registered in one `RuntimeWiringConfigurer` (`ExtendedScalars.GraphQLLong`, `DateTime`).
- Nullability is deliberate: a failed non-null field nulls the nearest nullable ancestor; `[Order!]!` allows `[]` only.
- Document non-obvious semantics with SDL descriptions (`"..."`), visible through introspection; `#` comments are not.

## Inputs

```java
public record OrderInputDto(
        @NotNull EOrderStatus status,
        @Size(max = 500) String note) {}
```

- Constraints on input components and controller parameters: `@Argument @Valid OrderInputDto input`, `@Argument @RequiredId String orderId`. Spring GraphQL validates `@Argument` itself: no `@Validated` on controllers.
- Partial updates: omitted / explicit null / value are three outcomes; use `ArgumentValue<T>` where they differ, avoid SDL defaults that defeat it, test all three.

## Controllers

```java
@Controller
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderMapper orderMapper;

    @QueryMapping
    @RequiresPermission("ORDER_VIEW")
    public OrderGql order(@Argument @RequiredId String orderId) {
        return orderMapper.toGql(orderService.getOrder(orderId));
    }

    @MutationMapping
    @RequiresPermission("ORDER_EDIT")
    public OrderGql updateOrder(@Argument @RequiredId String orderId, @Argument @Valid OrderInputDto input) {
        return orderMapper.toGql(orderService.updateOrder(orderId, orderMapper.toCommand(input)));
    }
}
```

- Method named after the schema field; mapping value only when the Java name differs.
- Bind, one service call, map. No business rules, no try/catch: exceptions go to the [resolver chain](errors.md#graphql-resolver-chain).
- Never return objects carrying internal state; `*Gql` DTO when the public shape differs from the domain record.
- Computed fields: a `<Type>FieldResolver` `@Controller` with `@SchemaMapping(typeName = "Order", field = "createdAt")`.
- Async service: return `CompletableFuture<OrderGql>` via `thenApply(orderMapper::toGql)`. Never `.join()`/`.get()` in a controller.
- A mutation returns the changed resource **only when confirmed**; otherwise a designed acceptance payload ([ACK vs confirmed](async-operations.md#submission-ack-confirmation)). Never a constant `true`.

## Pagination and batching

- Validate page/count and enforce a server maximum. Cursors are opaque, bound to the original filter; malformed/foreign → `BAD_REQUEST`. Stable order with a unique tie-breaker.
- N+1 (including remote calls): `@BatchMapping`, or `BatchLoaderRegistry` for explicit keys. Enforce access in batch loads; cap batch size. Test reduced I/O, not the annotation.

## Authorization

Every operation declares exactly one policy: `@RequiresPermission`, `@PreAuthorize("isAuthenticated()")`, or an entry in an explicit public-operations allowlist. A `SmartInitializingSingleton` scans `@Controller` beans (`AopUtils.getTargetClass`) and aborts startup on a missing policy, backed by a unit test over the same inspector.

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAuthority(T(com.example.auth.Permission).fromName('{value}').authority())")
public @interface RequiresPermission {
    String value();
}
```

- `{value}` templating needs Spring Security 6.4+ `AnnotationTemplateExpressionDefaults`; prove allow and deny in a slice test. Register new permissions in the catalog; validate names at startup.
- `@EnableMethodSecurity` once in the security config. Self-invocation and `new` objects are not enforced.
- An authority does not prove ownership: the service checks the caller's scope before reading, watching or commanding a resource.
- Never authorize by scanning document text; aliases and fragments defeat it.
- HTTP chain: enumerate public routes, restrict CORS. Global `permitAll` + wildcard CORS is never a template. Limit document size/depth for exposed endpoints.

## Tests

Slice and IT rules: [testing.md](testing.md#graphql-and-rest-slices-with-security).
