# SJ Launcher AI Agents

This folder contains the first five-specialist review runner.

## Specialists
1. Controls Agent
2. Crash Agent
3. Installer Agent
4. General Bug Fix Agent
5. Runtime Agent
6. Manager Agent (synthesizes and prioritizes findings)

## Current safety mode
Agents are read-only. They receive selected source files, produce a report, and cannot edit files, push commits, or change branches. The report is uploaded as a GitHub Actions artifact.

## GitHub setup
Add a repository Actions secret named OPENAI_API_KEY. Never put the key in source, workflow inputs, logs, or chat messages.
Run the workflow named SJ Launcher 5 AI Agents from Actions. For a manual run, supply a task and repository-relative source paths, one per line. It also runs on relevant source-code pushes to backup.
The workflow uses the OpenAI Agents SDK package openai-agents. API usage is billed separately from a ChatGPT subscription. The default model is gpt-6.3-astra; change OPENAI_MODEL in the workflow only if your API project uses a different available model.
