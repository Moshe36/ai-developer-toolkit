---
name: frontend-dev-guidelines
description: Use when writing, changing, debugging, testing, or reviewing React/TypeScript frontend code - components, features, Apollo GraphQL data, Redux state, forms, styling, i18n, or Cesium map work. Holds the team's conventions (feature layout, GraphQL operation placement and codegen, I*Props naming, container/presentational split, Toasts, he/en i18n). Not for backend/Java work or non-React frontends.
---

# Frontend Development Guidelines

Team conventions for React + TypeScript + Apollo Client + Redux Toolkit + Tailwind/shadcn frontends. Repository-local instructions and skills win on conflict. In an established repository, extend its existing conventions; never reorganize it to match these files.

## Before coding

- Resolve the actual layout from the repo, not from memory: where GraphQL operations and generated types live, which toast helper exists, how features are foldered. Examples in older docs may use stale paths — trace imports that actually resolve.
- Search for an existing component/hook that does this before creating a new one. Bug: reproduce or locate the failing path first. Review: report findings with file:line; edit only when asked.

## House rules (always apply)

- **Layout:** `src/features/{name}/{components,hooks,types}`; shared UI in `src/components/common/` (shadcn); aliases `@/` → `src/`, `@root/` → repo root.
- **Components:** `React.FC<I{Name}Props>`, props destructured in parameters, named + default export. Strict order inside the file: imports → interfaces → component (hooks: state → queries → effects; handlers; early returns; render) → default export.
- **Split:** a component that fetches data and renders UI splits into container (fetch + logic) and presentational (pure UI, props only).
- **Data:** GraphQL operations live under the repo's `graphql/operations/{feature}/{queries,mutations,subscriptions}/`; generated types are never edited by hand. After any `.graphql` change run `npm run graphql-typegen` and use the generated `*Dto` types and typed hooks.
- **Mutations:** wrap generated mutation hooks in a custom hook; never call them directly from components. Disable submit while `loading`. Toasts on success/error via the repo's toast helper with i18n keys, not raw strings.
- **Cache:** Immer `produce` for cache writes; `optimisticResponse` for delete/update when the result shape is known.
- **State:** local `useState` first; Redux Toolkit slices (`redux/slices/{name}Slice.ts`) only for genuinely global state, accessed via typed `useAppSelector`/`useAppDispatch`.
- **Forms:** React Hook Form + Yup; schema in a co-located static helper class (`{Name}FormHelper.schema`), `mode: 'onChange'`, root errors via `form.setError('root', ...)` with translated messages.
- **Styling:** Tailwind utilities + shadcn components; conditional classes via `cn(...)`. No new CSS files for what utilities cover.
- **i18n:** every user-facing string through `useTranslation` (he/en locales). No hardcoded Hebrew/English in JSX.
- **States:** loading, error, and empty are handled with early returns before the main render — every data component, no exceptions.
- **Never:** `any` (define the interface or use generated types), array index as list `key`, editing generated files, duplicating global Apollo error-link logic per component, memoizing everything by default (`useCallback` only for handlers passed as props or used in effect deps; `useMemo` only for expensive derivations).

## Load by task

Read one primary resource; add another only when the change crosses into it.

| Task | Resource |
|---|---|
| Component structure, container/presentational, forms | [component-patterns.md](resources/component-patterns.md) |
| Queries, mutations, subscriptions, cache, Apollo errors | [data-fetching.md](resources/data-fetching.md) |
| File/folder placement | [file-organization.md](resources/file-organization.md) |
| Styling, shadcn, Tailwind | [styling-guide.md](resources/styling-guide.md) |
| Performance work | [performance.md](resources/performance.md) |
| Cesium / 3D map work | [cesium-integration.md](resources/cesium-integration.md) |

## Work in vertical slices

Each slice crosses every layer it needs (GraphQL operation → codegen → hook → component → states → i18n) and is verified before the next. Never all operations, then all hooks, then all UI.

## Done

- Typecheck and lint pass; codegen is fresh (no uncommitted generated diff).
- The changed screen was actually run and seen — screenshot or explicit manual check of loading, error, empty, and success states, in both he (RTL) and en when layout changed.
- Report what was executed, what was only inspected, and what is blocked. Inspection is not a passing test.
