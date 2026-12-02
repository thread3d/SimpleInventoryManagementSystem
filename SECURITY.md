# Security Policy

## Supported versions

The current `1.1.x` line is supported with security fixes.

## Reporting a vulnerability

Do not open a public issue for a suspected vulnerability. Contact the maintainer
(`@thread3d`) privately through GitHub to arrange a private channel, and include
reproduction steps, affected endpoints, and any relevant configuration. You will
receive an acknowledgement and a remediation plan.

Private vulnerability reporting is not enabled on this private/free repository.
If the repository is made public or upgraded, enable the repository's Security
tab "Report a vulnerability" flow and update this section.

## Deployment guidance

- **Change the default credentials.** The development defaults
  (`admin`/`admin`, `user`/`user`) are for local use only. Override
  `INVENTORY_ADMIN_PASSWORD` and `INVENTORY_USER_PASSWORD` (and optionally the
  usernames) in every shared environment.
- **Serve over HTTPS.** HTTP Basic credentials must not travel over plain HTTP.
  Terminate TLS at a reverse proxy or load balancer.
- **Keep the shell local.** The Spring Shell CLI is a local, single-user front
  end and is not authenticated.
- **Restrict actuator and docs.** `/actuator/health` and `/actuator/info` are
  public by default; API docs and Swagger UI are public as well. Disable or
  network-restrict them if that is inappropriate for your deployment.
- **Rotate secrets.** Do not commit passwords, tokens, or `.env` files. Use the
  environment variables documented in the README.

## Repository controls

Dependabot is configured for Maven and GitHub Actions. Branch protection and
CodeQL code scanning are not enabled because this repository is private on a
free GitHub plan (those features require GitHub Pro or GitHub Advanced
Security). If the repository becomes public or is upgraded, enable branch
protection on `main` and CodeQL code scanning.
