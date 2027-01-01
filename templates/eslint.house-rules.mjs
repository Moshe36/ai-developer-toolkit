// House rules as code - ESLint flat config fragment.
// Merge into eslint.config.mjs. Start as warn, ratchet to error per directory.
// Mechanical rules live here so they can be deleted from prose guideline skills.
export default [
  {
    files: ['src/**/*.{ts,tsx}'],
    rules: {
      // Complexity budget (see docs/correction.md)
      complexity: ['warn', 10],
      'max-depth': ['warn', 3],
      'max-lines-per-function': ['warn', { max: 60, skipBlankLines: true, skipComments: true }],
      'max-lines': ['warn', { max: 400, skipBlankLines: true, skipComments: true }],
      'max-params': ['warn', 4],
      'max-nested-callbacks': ['warn', 3],

      // House rules that used to be prose
      '@typescript-eslint/no-explicit-any': 'error',
      'react/no-array-index-key': 'error',
      'no-restricted-imports': ['error', {
        patterns: [
          // Feature isolation: import another feature only via its public index.
          // Adjust the group patterns to the actual feature layout.
          { group: ['@/features/*/components/*', '@/features/*/hooks/*'],
            message: 'Import from the feature public index, not its internals.' },
          // Generated GraphQL types are read-only; edit the .graphql file and re-run codegen.
          { group: ['**/generatedTypes/*'], importNames: ['*'],
            message: 'Generated types: change the .graphql operation and re-run codegen instead.' },
        ],
      }],
    },
  },
];
