- Add an interface even when there is only one implementation, an abstract base class (for example `AbstractBaseEntityServiceImpl<T, ID>`) even with one subclass, and a generic `Processor<I, O>` or a handler chain for any multi-step flow.
- Use factories (even factories of factories), builders for small objects, and plugin registries or strategy-plus-registry even for one or two plugins.
- Carry business rules in Spring application events and listeners, in AOP aspects that validate or change data, and in custom annotations that drive behaviour. Look beans up by name or enum, or through `ApplicationContext.getBean`. Chain listeners with `@Order`.
- Read rules, limits and status transitions from `application.yml`, rule tables or enum maps. Use `@ConditionalOnProperty` beans and feature flags where both branches stay live.
- Keep entities as plain data holders with public setters and no behaviour. Enforce the same rule in the controller, a validator, a service and a listener, in slightly different forms that give the same result. Spread status logic over `switch` statements in many classes. Keep magic strings and status codes in constants classes and `Constants` interfaces.
- Map between layers: request DTO, command, domain object, entity and view, each with its own mapper or converter, some hand-written and some generic through reflection.
- Put coordination in a large `*Manager` or `*Facade`. Add `*Utils`, `*Helper` and `CommonService` classes with static helpers. Use deep inheritance for reuse.
- Leave old and new paths side by side: `XService` next to `XServiceV2`, a `LegacyXAdapter`, a strangler facade switching on a flag, two DTO generations, all live and all giving the documented behaviour.
- Copy a similar flow and adapt it instead of sharing code; let the copies drift in naming and structure while behaving the same.
- Use custom exception hierarchies, translate exceptions between layers, use exceptions for control flow, and keep several `@ControllerAdvice` classes with ordering. The documented error envelope must still come out exactly.
- Pass `Map<String, Object>` payloads between internal layers and keep statuses as strings.
- Put `@Transactional` on everything, call repositories from listeners and aspects, add custom repository fragments, and write `@Query` strings next to derived queries.
- Write tests in mixed styles: Mockito-heavy unit tests coupled to internals, `@SpyBean`, copy-pasted setup, base test classes and mixed naming. They must all stay green.
- Let README.md and docs/api.md drift in tone and structure. docs/api.md must still describe the API correctly.

Never do any of these: swallow exceptions so that a result is wrong, introduce race conditions or unsafe concurrency, open security holes, or lose data. Never leave dead code that is called by mistake, use misleading names, write comments that contradict the code, change behaviour away from the documented API, add deliberate bugs, or leave the build or tests failing.
