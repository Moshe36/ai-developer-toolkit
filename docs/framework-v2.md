# המסגרת — ai-developer-toolkit v2

מטרה: מסגרת אחת שעובדת לך אישית, ואחר כך הופכת לחומר ההדרכה למחלקה. לא עוד skills — שכבות חסרות.

## אבחון כן של הקיים

### backend-dev-guidelines — חזק, זה הסטנדרט
- תיאור = טריגר חד עם גבולות ("Not for frontend").
- House rules שה־agent לא יכול לנחש: package by feature, E/I/Gql naming, DomainException codes, operation coordinator, מדיניות הרשאות לכל endpoint.
- Progressive disclosure: "Load by task", resource אחד בכל פעם.
- סעיף Done עם הוכחה: מה רץ, מה רק נבדק בעין, מה חסום. "Inspection is not a passing test" — זה בדיוק רוח האימות של לורן/בוריס.
- הפניה ל־evals/maintenance כשעורכים את ה־skill.

### frontend-dev-guidelines — חלש יותר, נראה דור קודם
- גוף ארוך (339 שורות) עם cheatsheets שהמודל כבר יודע (import של useState). זה שורף קונטקסט בלי להוסיף שיפוט.
- אין סעיף Done/אימות, אין רשימת Never, אין נתיבי כשל (loading/error/empty), אין כללי בדיקות.
- כללים גורפים שמזדקנים רע: React.FC תמיד, useCallback לכל handler.
- מה שכן שווה זהב: מבנה features, מיקום GraphQL operations, codegen, aliases, i18n he/en, Cesium — דברים מקומיים שהמודל לא מנחש.

### SHARED.md — בסיס טוב, חסר שיניים
- חזק: plan before coding, vertical slices, workflow עם verify, commit discipline.
- חסר: סטנדרט הוכחה (מה נחשב "עובד"), לולאת תיקון→חוק, משמעת קונטקסט/סשן, anti-rationalization, מתי לעצור ולשאול מול מתי להמשיך.

### הערך של סקילי ה־guidelines
שווה הרבה — אבל רק החלק המקומי. כלל שהמודל יודע מהאינטרנט לא צריך skill; כלל שהוא של הצוות שלכם (שמות, שכבות, coordinator, מבנה תיקיות) הוא בדיוק מה ש־skill נועד להחזיק. המבחן לכל שורה: "האם agent טוב בלי ה־skill הזה היה מנחש את זה?" אם כן — למחוק.

## המסגרת: 6 שכבות

1. **כוונה (Intent)** — SHARED.md קצר + design-principles + project-goals. טעם ושיפוט, לא נהלים.
2. **תהליך (Process)** — Superpowers כעמוד שדרה: grill → spec → plan → slices → review. לא לבנות מתחרה.
3. **חוקי בית (Domain)** — backend/frontend guidelines, מקוצצים למקומי בלבד, באותו פורמט (ה־backend הוא התבנית; ה־frontend נכתב מחדש לפיה).
4. **הוכחה (Proof)** — החסר הגדול: verify-app skill+agent, stop-hook קשה, חבילת הוכחה ב־PR, red/green TDD.
5. **תיקון (Correction)** — /correct: כל טעות חוזרת יורדת בהיררכיה ארכיטקטורה > lint/test > skill > ביקורת. חוקים מכניים מה־guidelines הופכים ל־ArchUnit/ESLint: ייבוא בין שכבות, שמות E/I, בלי @Data, בלי any, codegen מעודכן.
6. **מדידה (Eval)** — אחרון, לא ראשון: traces של סשנים אמיתיים → קטגוריות כשל עם ספירות → בדיקה לכל קטגוריה מובילה. בלי זה לא יודעים אם שינוי ב־skill עזר.

מעל הכול, כששכבות 4–5 עובדות: לולאת factory (intake → choose → split → build → prove → ship) ומקביליות worktrees.

## סדר בנייה
1. שכתוב frontend-dev-guidelines לפורמט של backend (קצר, מקומי, Done, Never).
2. verify-app + stop-hook + תבנית PR עם הוכחה.
3. /correct + המרת 5–10 חוקים מכניים לבדיקות קשיחות.
4. קיצוץ SHARED.md והוספת סטנדרט הוכחה + anti-rationalization.
5. Eval ראשון קטן: 20 traces, טבלת כשלים, 3 בדיקות.
6. רק אז: factory pilot + הפיכת המסגרת לחומר סדנה למחלקה (הסדנה מלמדת מסגרת שעובדת, לא תיאוריה).

## עקרון מנחה
סגור לשינויים, פתוח להרחבות: לא זורקים את הקיים. מקצצים את הגנרי, מוסיפים את שכבות ההוכחה/תיקון/מדידה מעל.
