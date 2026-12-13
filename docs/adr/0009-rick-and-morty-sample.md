# 0009. Rick and Morty API for the sample feature

Status: superseded (2026-12-13) by ADR-0070; amended 2026-11-14 by ADR-0040. Init removed the sample feature

## Context
The SpaceX GraphQL gateway answers introspection, but every data resolver fails because the upstream REST API returns 522 (checked 2026-11-03). The sample must show real network success.

## Decision
Sample feature `characters` uses Rick and Morty: GraphQL for the paged list and detail, REST for a character's episodes (Ktor path), Coil images and list-detail scenes. A bundled fake data source backs tests, screenshots and `-Panikanso.sample.offline=true`.

## Consequences
The docs name the SpaceX graph as an alternative schema. Countries GraphQL is the fallback if the API goes away.
