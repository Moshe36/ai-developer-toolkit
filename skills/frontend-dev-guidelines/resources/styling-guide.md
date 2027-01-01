# Styling Guide

---

## Conditional Classes with `cn()`

Use `cn()` from `@/lib/utils` for all conditional class logic — never template literals.
```typescript
import { cn } from '@/lib/utils';

<div className={cn(
  "rounded font-medium transition-colors",
  {bg-blue-500 text-white : isActive },
  {opacity-50 cursor-not-allowed text-white : isDisabled },
  className
)} />
```

**Always spread `className` prop last** — lets consumers override without `!important`.

Prefer a component `variant` prop over long ternary chains of classes.

---

## Base Components

Base components live in `@/components/common/`. Always use our component that wraps the shadcn primitive before reaching for the primitive or raw HTML elements.

```typescript
import { Button } from '@/components/common/Button/Button';
import { Input } from '@/components/common/Input/Input';
import { Label } from '@/components/common/Label/Label';

const { t } = useTranslation();

<div className="space-y-4">
  <Label htmlFor="email">{t('email')}</Label>
  <Input id="email" type="email" placeholder={t('email')} />
  <Button variant="default">{t('save')}</Button>
</div>
```

Pass `className` to override defaults — `cn()` inside the components ensures your classes win:
```typescript
<Button className="w-full">{t('save')}</Button>
```

For deeper customization, edit the component file in `@/components/common/`.

---

## Responsive Design

Use `clamp()` with `vw` units for fluid sizing — no breakpoints needed for sizing.

```typescript
<h1 className="text-[clamp(1.5rem,3vw,2.5rem)]">{t('pageTitle')}</h1>
<div className="w-[clamp(280px,40vw,480px)]">...</div>
```

`clamp(MIN, PREFERRED, MAX)` — smallest size, `vw` value that scales with the viewport, largest size.

**Common values:**
| Use | Example |
|-----|---------|
| Page heading | `clamp(1.5rem, 3vw, 2.5rem)` |
| Body text | `clamp(0.875rem, 1.5vw, 1rem)` |
| Card width | `clamp(280px, 40vw, 480px)` |
| Modal width | `clamp(320px, 60vw, 720px)` |
| Section height | `clamp(200px, 30vw, 500px)` |

Use breakpoint prefixes (`md:`, `lg:`) only for **layout changes** (grid columns, flex direction) — not for sizing.
