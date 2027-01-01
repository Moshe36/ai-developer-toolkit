# Software Factory מעשי — מה לקחת מאנשי AI Core לריפו ai-developer-toolkit

נכתב 2027-01-01. בלי באזוורדס: רק פרקטיקות שאנשים ברשימה באמת מריצים, ממופות לפערים בריפו הנוכחי.

## מה כבר יש בריפו (ולא צריך לבנות מחדש)
- מקור אמת אחד עם symlinks ל־Claude Code / OpenCode / Codex / Copilot.
- `instructions/SHARED.md` + התאמות לכל כלי.
- Skills: backend/frontend guidelines עם resources ו־evals/maintenance, וגם grill-me, grill-with-docs, caveman, teach, skill-developer, backend-pr-review, error-tracking, mapping-project-overview, master-hld-generator, excalidraw-sequence-diagram, writing-clearly-and-concisely.
- `workshop/` — הדרכה שמשה מנסה להרים למחלקה שלו, לא מערכת eval אישית. נכון ל־2027-01-01 אין לו eval אמיתי למסגרת; בניית המסגרת/שיפורה קודמת לסדנה ולהערכה.
- Agents: plan-reviewer, code-architecture-reviewer, refactor-planner, error resolvers.
- Hooks: post-tool-use-tracker, verify-gate (+ OpenCode plugin), pre-push.
- `docs/superpowers/` עם specs ו־plans, ו־workshop.

המסקנה: שכבת ה־instructions וה־process קיימת. מה שחסר הוא שכבת **הוכחה** (verification), לולאת **תיקון→חוק**, ו**מצב עבודה על דיסק** ללופים ארוכים.

## 1. לורן טן (@poteto) — המפעל הוא לולאת הוכחה, לא צוות בוטים
הפרקטיקה: Collect → Choose → Split → Build → Prove → Ship. בוט קורא וממיין פידבק (לא מתקן), האדם בוחר מה שווה לעשות, lead bot חותך למשימות ולא כותב קוד, builders עובדים במקביל, ושום דבר לא מתמזג בלי הוכחה מהאפליקציה האמיתית (וידאו/צילום/לוג).
הכלל החד ביותר שלה: כל תיקון שאתה עושה ל־agent חייב לרדת למטה בהיררכיה — ארכיטקטורה שמונעת את הבעיה > lint/test ש־CI תופס > skill/rule > ביקורת אנושית אחרונה. טעות חוזרת הופכת לבדיקה, אז היא יכולה לקרות רק פעמיים.
והאזהרה שלה נגד עצמה: להתחיל מאפס skills ולהוסיף רק לפי עדות כשל, לא להעתיק 60 skills.

מה לקחת לריפו:
- `skills/verify-app/` — תבנית verification skill לכל אפליקציה: Launch / Doctor / Drive / Evidence / Cleanup + מפת flows. ל־React: Playwright + צילום מסך. ל־Java: הרצת שירות + curl + לוגים.
- `commands/correct.md` — פקודה שמקבלת תיקון שעשית ל־agent ומחזירה הצעה היכן לקבע אותו בהיררכיה למעלה, עם diff מוכן (lint rule / test / שורת SHARED.md).
- שלושה קבצי כוונה קצרים במקום עוד skills: `design-principles.md`, `project-goals.md`, `empirical-research.md` (השלושה שלורן סימנה ל־2027).

## 2. בוריס צ'רני (@bcherny) + סיימון וויליסון (@simonw) — אימות הוא המנוף מספר 1
בוריס: plan mode לפני קוד, CLAUDE.md חי שמתעדכן בכל טעות, subagents של code-simplifier ו־verify-app, hooks שמפרמטים אוטומטית, ו־stop hook שלא נותן לסיים לפני אימות. הטיפ המרכזי שלו: תן ל־agent דרך לאמת את העבודה שלו — זה מכפיל איכות.
סיימון: "First run the tests" בתחילת סשן, red/green TDD (טסט נכשל קודם, מוכח שהוא נכשל, ואז מימוש מינימלי), וחבילת הוכחה בכל PR.

מה לקחת לריפו:
- `agents/verify-app.md` ו־`agents/code-simplifier.md` (יש לך reviewers, אין לך מאמת מריץ).
- Hook קשה במקום תזכורת רכה: ה־hooks הנוכחיים מזכירים; להוסיף stop-hook שמריץ את פקודת האימות של הפרויקט וחוסם "סיימתי" בלי פלט ירוק.
- תבנית PR עם proof package: פקודת baseline + פלט, טסט אדום, טסט ירוק, צילום/לוג, סיכון שנשאר.

## 3. ג'פרי האנטלי (@GeoffreyHuntley) — Ralph: מצב על דיסק, קונטקסט טרי, backpressure
הלופ: כל איטרציה agent חדש עם קונטקסט ריק קורא `PROMPT.md` + `specs/*` + `fix_plan.md`, עושה משימה אחת, מריץ בדיקות, commit, יוצא. הזיכרון הוא קבצים ו־git, לא חלון שיחה. האיכות נקבעת על ידי backpressure — בדיקות שדוחות עבודה רעה — ועל ידי signs: כל כשל שיטתי הופך לשורה ב־AGENTS.md או לטסט.
גבולות בטיחות: sandbox, מקסימום איטרציות, תקציב, בלי הרשאות push ל־main. לא להריץ ללא פיקוח על קוד production/on-prem.

מה לקחת לריפו:
- `factory/` עם תבניות: `PROMPT.md`, `fix_plan.md`, `specs/`, וסקריפט לופ עם תקרה (איטרציות + תקציב + branch נפרד).
- פיילוט על ריפו צדדי אחד עם specs ברורים, לא על המונוליט בעבודה.

## 4. ג'סי וינסנט (@obra) + מאט פוקוק (@mattpocockuk) + אדי אוסמני (@addyosmani) — עיצוב skills
ג'סי (Superpowers, שכבר בשימוש אצלך): brainstorming עם שער אישור עיצוב, תוכנית במשימות של 2–5 דקות עם נתיבים מדויקים, subagent טרי לכל משימה, ביקורת דו־שלבית (תאימות ל־spec, ואז איכות קוד).
מאט: הפרדה בין skills שהמשתמש מפעיל (מתזמרים) ל־skills שהמודל מפעיל (מבצעים), ו־grill-me — ה־agent מראיין אותך לפני שהוא בונה.
אדי: לכל skill טבלת anti-rationalization ו־Red Flags — תירוצים שה־agent ינסה, והתשובה להם מראש. הפרדה בין Verify (עובד?) ל־Review (טוב?).

מה לקחת לריפו:
- ביקורת skills קיימים: תיאור = טריגר חד, גוף קצר, resources רק ב־progressive disclosure. להוסיף anti-rationalization לכל skill מרכזי.
- לסמן כל skill כ־user-invoked או model-invoked, ולא לערבב. (grill-me ו־grill-with-docs כבר קיימים בריפו — לא לבנות מחדש.)

## 5. מיטשל האשימוטו (@mitchellh) + ארמין רונאכר (@mitsuhiko) — ה־harness והקוד עצמו
מיטשל: תמיד agent אחד עובד — כשאתה כותב הוא מתכנן, כשהוא כותב אתה מבקר. משימות מחקר והשוואות מואצלות כמו קוד. כל טעות = שיפור harness, לא רק תיקון.
ארמין: קוד ש־LLM קורא בקלות — שמות ארוכים ומתארים, בלי ירושה מתוחכמת, SQL פשוט, הדבר הטיפשי ביותר שעובד. כלים מהירים ב־Makefile/סקריפטים במקום MCP כשאפשר, לוגים תמיד לקובץ כדי שה־agent יאבחן את עצמו, build מתחת ל־5 שניות.

מה לקחת לריפו:
- תור מחקר: `commands/research-queue.md` — רשימת שאלות שה־agent חוקר בזמן שאתה עובד על משהו אחר.
- תקן פרויקט: `scripts/verify.*` אחד מהיר (build+test+lint), לוגים לקובץ, פלט קצר וברור ל־agent. ל־Java: ArchUnit/lint כ־backpressure. ל־React: typecheck+lint+Playwright smoke.

## 6. חמל חוסיין (@HamelHusain) + שריה שנקר (@sh_reya) — evals מהכשל האמיתי
לא להתחיל ממדדים גנריים. לאסוף traces אמיתיים של סשנים, לקרוא 30–100, לכתוב הערה חופשית על הכשל הראשון בכל אחד (open coding), לקבץ לקטגוריות עם ספירות (axial coding), ורק אז לבנות בדיקה לכל קטגוריית כשל מובילה — בדיקת קוד אם אפשר, שופט בינארי pass/fail אם צריך שיפוט.

מה לקחת לריפו:
- `evals/traces/` + טבלת failure taxonomy. כל שינוי ב־skill/SHARED.md נמדד מול אותם traces לפני/אחרי. זה הופך את הריפו ממשהו שמרגיש נכון למשהו שנמדד.

## 7. דיוויד חורשיד (@DavidKPiano) — ליבה דטרמיניסטית, מעטפת agentic
חוקי עסק בתוך פרומפט ארוך קשים לבדיקה. state machine מפורש הופך התנהגות agent לצפויה: מצבים, מעברים, guards, ואישור אנושי במעברים מסוכנים.

מה לקחת לריפו:
- לזרימות agent בעבודה (אישורים, שליחת מייל, שינוי נתונים): מודל מצבים מפורש + human approval gate, לא פרומפט.

## סדר ביצוע מוצע
שבוע 1 (המנוף הגדול ביותר): verify-app skill+agent, stop-hook אימות, תבנית PR עם הוכחה, פקודת /correct.
חודש 1: פיילוט factory על ריפו אחד (intake→split→build→prove, אתה בוחר וממזג), traces+evals ל־skills, ביקורת skills עם anti-rationalization.
אחר כך: לופ Ralph מבוקר, state-machine gates לזרימות רגישות, מקביליות של 2–3 worktrees (לא 15 — צוואר הבקבוק הוא הביקורת שלך).

## מה לא לקחת
- לא להעתיק את pstack/Superpowers/Addy כמות שהם — שלושה פאקים מתחרים על אותו תפקיד. לבחור עמוד שדרה אחד (Superpowers כבר אצלך) ולייבא רעיונות בודדים.
- לא מספרי PR כיעד. היעד הוא שיעור revert נמוך והוכחה בכל מיזוג.
- לא multi-agent לפני שיש אימות. בלי הוכחה, עוד agents = עוד רעש מהר יותר.
- לא MCP לכל דבר. סקריפט/CLI מהיר וברור מנצח כשאפשר.
