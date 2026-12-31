const config = {
  extends: ['@commitlint/config-conventional'],
  parserPreset: {
    parserOpts: {
      // Allow an optional emoji shortcode before the conventional header.
      headerPattern: /^(?::\w+:\s*)?(\w+)(?:\(([^)]+)\))?: (.+)$/,
      headerCorrespondence: ['type', 'scope', 'subject'],
    },
  },
  plugins: [
    {
      rules: {
        'github-issue': ({ type, header, references }: {
          type: string | null;
          header: string;
          references: readonly unknown[];
        }) => {
          if (type !== 'fix' && type !== 'feat') return [true];

          // GitHub appends the PR number to squash titles.
          const hasPrSuffix = / \(#\d+\)$/.test(header);
          return [
            references.length > (hasPrSuffix ? 1 : 0),
            'If this change relates to a GitHub issue, add a footer such as Refs: #123',
          ];
        },
      },
    },
  ],
  rules: {
    // PRs link issues in the description, so lint only the title format in that step.
    'github-issue': [process.env.COMMITLINT_PR_TITLE === 'true' ? 0 : 1, 'always'],
    'body-leading-blank': [1, 'always'],
    'body-max-line-length': [2, 'always', 100],
    'footer-leading-blank': [1, 'always'],
    'header-max-length': [2, 'always', 100],
    'subject-case': [2, 'never', ['sentence-case', 'start-case', 'pascal-case', 'upper-case']],
    'subject-empty': [2, 'never'],
    'subject-full-stop': [2, 'never', '.'],
    'type-case': [2, 'always', 'lower-case'],
    'type-empty': [2, 'never'],
    'type-enum': [
      2,
      'always',
      ['chore', 'ci', 'docs', 'feat', 'fix', 'refactor', 'revert', 'style', 'test'],
    ],
    'scope-case': [2, 'always', 'lower-case'],
    'scope-empty': [2, 'never'],
    'scope-enum': [
      2,
      'always',
      [
        // Editor integration and indentation rendering
        'editor',
        'indentation',
        'rendering',
        'colors',
        'filters',
        'settings',
        'client',
        // Plugin metadata, packaging and repository maintenance
        'plugin',
        'build',
        'release',
        'tooling',
        'agents',
        'repo',
      ],
    ],
  },
};

export default config;
