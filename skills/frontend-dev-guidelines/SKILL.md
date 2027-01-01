---
name: frontend-dev-guidelines
description: Use when writing, changing, debugging, or reviewing React/TypeScript frontend code - components, features, Apollo GraphQL data, Redux state, forms, styling, i18n, or Cesium map work. Holds the team's conventions (feature layout, GraphQL operation placement and codegen, I*Props naming, container/presentational split, Toasts, he/en i18n). Not for backend/Java work or non-React frontends.
---

# Frontend Development Guidelines

Team conventions for React + TypeScript + Apollo Client + Redux Toolkit + Tailwind/shadcn frontends. Repository-local instructions and skills win on conflict. In an established repository, extend its existing conventions; never reorganize it to match these files.

## Before coding

- Confirm the layout below against the repo before adding files; trace imports that actually resolve.
- Search for an existing component/hook that does this before creating a new one. Bug: reproduce or locate the failing path first. Review: report findings with file:line; edit only when asked.

## House rules (always apply)

- **Layout:** `src/features/{name}/{components,hooks,types}`; base components shared across the app in `src/components/common/`; GraphQL in `src/backendApi/graphql/`; Redux in `src/redux/`; locales in `src/i18n/locales/{en,he}.json`; aliases `@/` → `src/`, `@root/` → repo root.
- **Components:** `React.FC<I{Name}Props>`, props destructured in parameters, named + default export. Strict order inside the file: imports → interfaces → component (hooks: state → queries → effects; handlers; early returns; render) → default export.
- **Split:** a component that fetches data and renders UI splits into container (fetch + logic) and presentational (pure UI, props only).
- **Data:** GraphQL operations live in `src/backendApi/graphql/operations/{feature}/{queries,mutations,subscriptions}/`; generated files (`src/backendApi/graphql/generatedTypes/types.ts`, `apollo-helpers.ts`) are never edited by hand. After any `.graphql` change run `npm run graphql-typegen` and use the generated `*Dto` types and typed hooks.
- **Hooks:** wrap generated query, mutation and subscription hooks in a feature custom hook; components never call generated hooks directly.
- **Mutations:** disable submit while `loading`. Toasts on success/error via `Toasts.success` / `Toasts.error` with i18n keys, not raw strings.
- **Cache:** Immer `produce` for cache writes; `optimisticResponse` for delete/update when the result shape is known.
- **State:** local `useState` first; Redux Toolkit slices (`redux/slices/{name}Slice.ts`) only for genuinely global state, accessed via typed `useAppSelector`/`useAppDispatch`.
- **Forms:** React Hook Form + Yup; schema in a co-located static helper class (`{Name}FormHelper.schema`), `mode: 'onChange'`, root errors via `form.setError('root', ...)` with translated messages.
- **Styling:** use the app's own components from `src/components/common/` before raw shadcn primitives or HTML elements; Tailwind utilities; conditional classes via `cn(...)` from `@/lib/utils`, with the consumer's `className` last. Fluid sizing with `clamp()`; breakpoints (`md:`, `lg:`) only for layout changes.
- **i18n:** every user-facing string through `useTranslation` (he/en locales). No hardcoded Hebrew/English in JSX.
- **States:** loading, error, and empty are handled with early returns before the main render — every data component, no exceptions.
- **Never:** `any` (define the interface or use generated types), array index as list `key`, editing generated files, duplicating global Apollo error-link logic per component, manual memoization where the project runs React Compiler, memoizing everything by default where it doesn't ([performance.md](resources/performance.md)).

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

- The repo's `package.json` typecheck and lint scripts pass; codegen ran after every `.graphql` change.
- The changed screen was actually run and seen — screenshot or explicit manual check of loading, error, empty, and success states, in both he (RTL) and en when layout changed.
- Report what was executed, what was only inspected, and what is blocked. Inspection is not a passing test.
