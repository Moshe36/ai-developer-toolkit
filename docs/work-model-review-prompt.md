# פרומפט למודל החזק במחשב העבודה — סדר ושיפורים, בלי דוגמאות מהקודבס

הדבק את זה למודל בעבודה, עם גישה לריפו ai-developer-toolkit בלבד. לא מוסיפים דוגמאות מהקודבס של העבודה — מה שקיים במסמכים מספיק. המטרה: סדר, עקביות, קיצוץ.

---

You are reviewing draft agent skills for the ai-developer-toolkit repo. Scope is the toolkit repo only. Do NOT pull examples, code, or conventions from any work codebase, and do not invent new rules. The existing material is enough — the job is order, consistency, and trimming.

Drafts to review (in the toolkit-draft folder / attached):
1. skills/frontend-dev-guidelines/SKILL.md (trimmed rewrite, 51 lines, replaces the 339-line original; resources unchanged)
2. skills/verify-app/SKILL.md (new)
3. agents/verify-app.md (new)

Check:
1. Did the trimmed frontend skill lose any local convention that exists in the original skill or its resources? List losses only, with the source line in the toolkit repo.
2. Internal contradictions inside the toolkit docs themselves (paths, Toasts vs react-hot-toast, Constats vs Constants): flag each, propose the single consistent wording, but do not resolve from external code — mark what the repo owner must decide.
3. What is still generic knowledge a strong model already has and should be deleted from all three drafts?
4. Consistency with the backend-dev-guidelines format (trigger description, Before coding, House rules, Load by task, Done): where do the drafts deviate, and is the deviation justified?
5. Verify-app: is anything unrealistic for a React+Apollo / Spring Boot on-prem stack, stated generically? Tighten wording only.
6. Suggest the skill-rules.json entry for verify-app (keywords, intent patterns, enforcement) matching the existing file's style.

Output: findings grouped as Lost / Contradiction / Delete / Inconsistent, each with the toolkit file and line. Then a revised draft only where a finding requires it, as a diff. Keep everything generic — nothing proprietary.
