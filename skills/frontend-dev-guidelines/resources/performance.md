# Performance

Measure before optimizing (React DevTools Profiler). No memoization "just in case".

---

## First: does the project run React Compiler?

Check `package.json` / build config for `babel-plugin-react-compiler` (React 19 projects may have it).

**With React Compiler:**
- Don't write new `useMemo`, `useCallback` or `React.memo` — the compiler memoizes.
- Don't remove existing ones as a drive-by; it can change effect dependencies. Remove only in a dedicated change.
- Follow the Rules of React (pure render, no mutating props/state, hooks at top level). The compiler skips components that break them.

**Without React Compiler:**

| Tool | Use only when |
|------|---------------|
| `useCallback` | Function is passed as a prop to a memoized child, or used in effect deps |
| `useMemo` | Filter / sort / transform over large arrays, or building derived structures |
| `React.memo` | Component renders often with the same props (e.g. list items) |

Skip them for cheap work and inline handlers that never leave the component.

---

## Debounced search

Debounce the input, then pass the debounced value to the feature hook:

```typescript
export const SearchPanel: React.FC = () => {
  const { t } = useTranslation();
  const [searchTerm, setSearchTerm] = useState('');
  const [debouncedTerm] = useDebounce(searchTerm, 300);
  const { results } = useSearchPosts(debouncedTerm); // feature hook; uses `skip` when term is empty

  return (
    <Input
      value={searchTerm}
      onChange={(e) => setSearchTerm(e.target.value)}
      placeholder={t('search')}
    />
  );
};
```

| Use case | Delay |
|----------|-------|
| Search / filter | 300–500ms |
| Real-time validation | 100–200ms |
| Auto-save | 1000ms |

---

## Forms — watch specific fields

```typescript
// ❌ Re-renders on every field change
const formValues = watch();

// ✅ Re-renders only when these fields change
const [username, email] = watch(['username', 'email']);
```

---

## Checklist

- Intervals, timeouts and event listeners are cleaned up in the `useEffect` return. Apollo subscriptions clean up on unmount by themselves.
- Never define a component inside another component's body — it remounts on every render, compiler or not.
- Lists use stable IDs as `key`.
