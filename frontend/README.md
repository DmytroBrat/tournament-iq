# TournamentIQ Web

The React workspace provides tournament selection, team and football field registration, manual match entry, and generated match schedule preview and save.

## Local development

Use Node.js 22.12+ and npm. Run `npm ci` and `npm run dev` here, then open `http://localhost:5173`. Vite proxies API requests to the backend on port 8080. See the [root README](../README.md) for the backend startup command. Run `npm test` for scheduling state tests and `npm run build` for type-checking and the production build.

## Architecture

- [Web container](<../docs/Target Architecture (HLD)/v1/Containers/Web.md>)
- [Tournament Workspace](<../docs/System Architecture (LLD)/Web/Tournament Workspace.md>)
