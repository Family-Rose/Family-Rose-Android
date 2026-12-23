# Security Policy

## Reporting a Vulnerability

If you discover a security issue in Family Rose Android (such as credential handling, Supabase Row Level Security bypasses, exported component issues, or unsafe intent handling), please **do not** open a public issue.

Instead, report it privately via GitHub **Security Advisories** (if enabled) or contact the maintainer through the repository owner's profile. Include:
- A clear description of the vulnerability and potential impact.
- Steps to reproduce or a proof of concept.
- Affected version / commit hash.

## Secret Hygiene

- This repository does not store private server credentials, `service_role` keys, or signing keystores.
- Supabase URLs referenced in `BuildConfig` are client-side project endpoints intended to be protected strictly by **Row Level Security (RLS)** on Supabase.
- `local.properties` is excluded from version control via `.gitignore`.
