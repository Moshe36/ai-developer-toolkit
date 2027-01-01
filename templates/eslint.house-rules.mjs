// House rules as code - ESLint flat config fragment.
// Run from the toolkit through eslint.config.mjs today (pr skill). When a team adopts it,
// merge into its eslint.config.mjs after the typescript-eslint and eslint-plugin-react configs
// (they register the @typescript-eslint/ and react/ rules). ESLint 9+.
// Start as warn, ratchet to error per directory.
// Mechanical rules live here so they can be deleted from prose guideline skills.
export default [
  {
    files: ['src/**/*.{ts,tsx}'],
    // describe/it callbacks are long and nested by design
    ignores: ['**/*.test.{ts,tsx}', '**/*.spec.{ts,tsx}'],
    rules: {
      // Complexity budget (see docs/correction.md)
      complexity: ['warn', 10],
      'max-depth': ['warn', 3],
      'max-lines-per-function': ['warn', { max: 60, skipBlankLines: true, skipComments: true }],
      'max-lines': ['warn', { max: 400, skipBlankLines: true, skipComments: true }],
      'max-params': ['warn', 4],
      'max-nested-callbacks': ['warn', 3],
    },
  },
  {
    files: ['src/**/*.{ts,tsx}'],
    rules: {
      // House rules that used to be prose (frontend-dev-guidelines "Never")
      '@typescript-eslint/no-explicit-any': 'error',
      'react/no-array-index-key': 'error',
    },
  },
  {
    // Components use the feature hook that wraps a generated hook, never the generated hook itself.
    // Generated *Dto types stay importable. Editing generated files is a codegen diff check, not a lint rule.
    // shortcut: matches the @/ alias only, not relative paths; add a relative group if the repo uses them.
    files: ['src/features/**/components/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': ['error', {
        patterns: [{
          group: ['@/backendApi/graphql/generatedTypes/*'],
          importNamePattern: '^use',
          message: 'Wrap the generated hook in a feature hook (features/<name>/hooks) and use that.',
        }],
      }],
    },
  },
];
