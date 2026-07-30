# Phase 17 Discussion Log

**Date:** 2026-07-30
**Mode:** `--auto`
**Phase:** Matching Studio Drawer IA

## Gray areas (all auto-selected)

1. Primary navigation chrome
2. Identity chrome
3. Section content split (Matching / Responses / Faults)
4. MatchingRuleFields preservation
5. Try-match shell placement

## Auto decisions

| Area | Question | Selected (recommended) |
|------|----------|------------------------|
| Navigation | Tabs vs Collapse vs split? | Ant Design Tabs: 匹配\|响应\|故障\|试匹配 |
| Branch list | Placement? | Persistent rail + selectedBranchIndex |
| Identity | Keep method/path visible? | Sticky/persistent header strip |
| Try-match | Tab vs footer? | Dedicated 试匹配 tab; placeholder shell only |
| MatchingRuleFields | Rewrite vs relocate? | Relocate/compose; Vitest green |

## Deferred

TRY-* → Phase 18; OR-* → Phase 19; live send / multipart → Future
