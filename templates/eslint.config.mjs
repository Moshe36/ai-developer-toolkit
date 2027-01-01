// Standalone config so the pr skill can lint a project without touching it:
//   cd <project>; & "$env:AI_TOOLKIT\templates\node_modules\.bin\eslint.cmd" --config "$env:AI_TOOLKIT\templates\eslint.config.mjs" <files>
// `files` globs resolve from the project (cwd), so the project's own ESLint config is not used.
// ESLint 9: eslint-plugin-react does not support ESLint 10 yet.
import tseslint from 'typescript-eslint';
import react from 'eslint-plugin-react';
import houseRules from './eslint.house-rules.mjs';

export default [
  {
    files: ['**/*.{ts,tsx}'],
    languageOptions: { parser: tseslint.parser, parserOptions: { ecmaFeatures: { jsx: true } } },
    plugins: { '@typescript-eslint': tseslint.plugin, react },
    settings: { react: { version: 'detect' } },
    // project eslint-disable comments may name plugins this config does not load
    linterOptions: { reportUnusedDisableDirectives: 'off' },
  },
  ...houseRules,
];
