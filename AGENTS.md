# Project rules for AI agents

## Workshop deck

`workshop/agentic-workshop.pptx` contains manual edits by the user and is the source of truth.

- Never regenerate, rebuild or overwrite the whole deck. Change only the slides the user asks for.
- Edit existing slides directly in the .pptx through PowerPoint COM.
- For new slides only: design them with the helpers in `workshop/deck-src/build-deck.js`, build to a temp file, and copy the single slide in with `workshop/deck-src/replace-slides.ps1`. `build-deck.js` is a slide factory, not a mirror of the deck.
- Slide numbers are PowerPoint slide-number fields. Never type slide numbers as text.
- Read `workshop/workshop-guideline.md` before working on the deck. It and the deck are the only sources of truth.
- Building a new slide: `cd workshop/deck-src`, `npm install pptxgenjs --no-save`, `node build-deck.js $env:TEMP\opencode\deck-build.pptx`, then `.\replace-slides.ps1 -Built $env:TEMP\opencode\deck-build.pptx -Title "Slide title" -At <n> -Mode Insert` (or `-Mode Replace`).
- PowerPoint must be closed before COM edits; an open deck is locked (EBUSY, CO_E_SERVER_EXEC_FAILURE).
- Visual check: export only the affected slides to PNG through COM (`$p.Slides(n).Export(path,'PNG',1600,900)`).
