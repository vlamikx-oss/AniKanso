# Mutation probe log

Every request and response; the token and the Viewer's id and name are redacted.

### 1. Viewer and its options

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:03:19 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
query { Viewer { id name options { titleLanguage staffNameLanguage displayAdultContent activityMergeTime disabledListActivity { type disabled } } mediaListOptions { scoreFormat } } }
```

```json
{
 "data": {
  "Viewer": {
   "id": <viewer-id>,
   "name": "<viewer-name>",
   "options": {
    "titleLanguage": "ENGLISH",
    "staffNameLanguage": "ROMAJI_WESTERN",
    "displayAdultContent": true,
    "activityMergeTime": 720,
    "disabledListActivity": [
     {
      "type": "CURRENT",
      "disabled": false
     },
     {
      "type": "PLANNING",
      "disabled": false
     },
     {
      "type": "COMPLETED",
      "disabled": false
     },
     {
      "type": "DROPPED",
      "disabled": false
     },
     {
      "type": "PAUSED",
      "disabled": false
     },
     {
      "type": "REPEATING",
      "disabled": false
     }
    ]
   },
   "mediaListOptions": {
    "scoreFormat": "POINT_10_DECIMAL"
   }
  }
 }
}
```

### 2. Rate: 1 field

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:03:19 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
query { Viewer { id } }
```

```json
{
 "data": {
  "Viewer": {
   "id": <viewer-id>
  }
 }
}
```

### 3. Rate: 3 aliased fields

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:03:19 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 25

```graphql
query { a: Viewer { id } b: Viewer { id } c: Viewer { id } }
```

```json
{
 "data": {
  "a": {
   "id": <viewer-id>
  },
  "b": {
   "id": <viewer-id>
  },
  "c": {
   "id": <viewer-id>
  }
 }
}
```

### 4. Rate: 1 field

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:03:20 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 24

```graphql
query { Viewer { id } }
```

```json
{
 "data": {
  "Viewer": {
   "id": <viewer-id>
  }
 }
}
```

### 5. The throwaway media

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:03:32 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 23

```graphql
query ($id: Int) { Media(id: $id) { id type format status episodes chapters isAdult title { userPreferred } mediaListEntry { id } } }
```

Variables: `{"id": 108444}`

```json
{
 "data": {
  "Media": {
   "id": 108444,
   "type": "ANIME",
   "format": "TV",
   "status": "FINISHED",
   "episodes": 12,
   "chapters": null,
   "isAdult": false,
   "title": {
    "userPreferred": "Try Knights"
   },
   "mediaListEntry": null
  }
 }
}
```

### 6. L1 create: save by mediaId, no id, no entry

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:03:44 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 22

```graphql
mutation ($mediaId: Int, $status: MediaListStatus) { SaveMediaListEntry(mediaId: $mediaId, status: $status) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"mediaId": 108444, "status": "PLANNING"}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "PLANNING",
   "score": 0,
   "score100": 0,
   "progress": 0,
   "progressVolumes": null,
   "repeat": 0,
   "private": false,
   "notes": null,
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": null,
    "month": null,
    "day": null
   },
   "completedAt": {
    "year": null,
    "month": null,
    "day": null
   },
   "updatedAt": 1797163424,
   "createdAt": 1797163424
  }
 }
}
```

### 7. L2 PLANNING → CURRENT

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:03:56 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 21

```graphql
mutation ($id: Int, $status: MediaListStatus) { SaveMediaListEntry(id: $id, status: $status) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "status": "CURRENT"}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "CURRENT",
   "score": 0,
   "score100": 0,
   "progress": 0,
   "progressVolumes": null,
   "repeat": 0,
   "private": false,
   "notes": null,
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": null,
    "month": null,
    "day": null
   },
   "completedAt": {
    "year": null,
    "month": null,
    "day": null
   },
   "updatedAt": 1797163436,
   "createdAt": 1797163424
  }
 }
}
```

### 8. L3 baseline: progress, scoreRaw, notes, both dates, repeat

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:04:08 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 20

```graphql
mutation ($id: Int, $progress: Int, $scoreRaw: Int, $notes: String, $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput, $repeat: Int) { SaveMediaListEntry(id: $id, progress: $progress, scoreRaw: $scoreRaw, notes: $notes, startedAt: $startedAt, completedAt: $completedAt, repeat: $repeat) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "progress": 2, "scoreRaw": 70, "notes": "probe", "repeat": 1, "startedAt": {"year": 2026, "month": 12, "day": 1}, "completedAt": {"year": 2026, "month": 12, "day": 2}}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "CURRENT",
   "score": 7,
   "score100": 70,
   "progress": 2,
   "progressVolumes": null,
   "repeat": 1,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 2
   },
   "updatedAt": 1797163448,
   "createdAt": 1797163424
  }
 }
}
```

### 9. L4 omitted arguments: only id and progress in the document

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:04:20 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
mutation ($id: Int, $progress: Int) { SaveMediaListEntry(id: $id, progress: $progress) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "progress": 3}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "CURRENT",
   "score": 7,
   "score100": 70,
   "progress": 3,
   "progressVolumes": null,
   "repeat": 1,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 2
   },
   "updatedAt": 1797163460,
   "createdAt": 1797163424
  }
 }
}
```

### 10. L5 omitted arguments: every argument declared, variables hold only id and progress

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:04:33 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "progress": 4}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "CURRENT",
   "score": 7,
   "score100": 70,
   "progress": 4,
   "progressVolumes": null,
   "repeat": 1,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 2
   },
   "updatedAt": 1797163473,
   "createdAt": 1797163424
  }
 }
}
```

### 11. L6 explicit null completedAt (variables)

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:04:45 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 27

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "completedAt": null}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "CURRENT",
   "score": 7,
   "score100": 70,
   "progress": 4,
   "progressVolumes": null,
   "repeat": 1,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": null,
    "month": null,
    "day": null
   },
   "updatedAt": 1797163485,
   "createdAt": 1797163424
  }
 }
}
```

### 12. L7 save by mediaId, no id, entry exists

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:04:57 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"mediaId": 108444, "progress": 5}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "CURRENT",
   "score": 7,
   "score100": 70,
   "progress": 5,
   "progressVolumes": null,
   "repeat": 1,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": null,
    "month": null,
    "day": null
   },
   "updatedAt": 1797163497,
   "createdAt": 1797163424
  }
 }
}
```

### 13. L8 CURRENT, progress reaches the total (12)

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:05:09 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 25

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "progress": 12}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "COMPLETED",
   "score": 7,
   "score100": 70,
   "progress": 12,
   "progressVolumes": null,
   "repeat": 1,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163509,
   "createdAt": 1797163424
  }
 }
}
```

### 14. L9 reset: CURRENT, progress 1, no completedAt

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:05:21 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "status": "CURRENT", "progress": 1, "completedAt": null}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "CURRENT",
   "score": 7,
   "score100": 70,
   "progress": 1,
   "progressVolumes": null,
   "repeat": 1,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": null,
    "month": null,
    "day": null
   },
   "updatedAt": 1797163521,
   "createdAt": 1797163424
  }
 }
}
```

### 15. L10 CURRENT → COMPLETED with no completedAt

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:05:33 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "status": "COMPLETED"}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "COMPLETED",
   "score": 7,
   "score100": 70,
   "progress": 12,
   "progressVolumes": null,
   "repeat": 1,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163533,
   "createdAt": 1797163424
  }
 }
}
```

### 16. L11 COMPLETED → REPEATING, progress 1

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:05:46 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 27

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "status": "REPEATING", "progress": 1}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "REPEATING",
   "score": 7,
   "score100": 70,
   "progress": 1,
   "progressVolumes": null,
   "repeat": 1,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163546,
   "createdAt": 1797163424
  }
 }
}
```

### 17. L12 REPEATING → COMPLETED

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:05:58 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "status": "COMPLETED"}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "COMPLETED",
   "score": 7,
   "score100": 70,
   "progress": 12,
   "progressVolumes": null,
   "repeat": 2,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163558,
   "createdAt": 1797163424
  }
 }
}
```

### 18. L13 COMPLETED → REPEATING, progress 1 (again)

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:06:10 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 25

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "status": "REPEATING", "progress": 1}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "REPEATING",
   "score": 7,
   "score100": 70,
   "progress": 1,
   "progressVolumes": null,
   "repeat": 2,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163570,
   "createdAt": 1797163424
  }
 }
}
```

### 19. L14 REPEATING, progress reaches the total (12)

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:06:22 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
mutation ($id: Int, $mediaId: Int, $status: MediaListStatus, $score: Float, $scoreRaw: Int, $progress: Int, $progressVolumes: Int, $repeat: Int, $priority: Int, $private: Boolean, $notes: String, $hiddenFromStatusLists: Boolean, $customLists: [String], $advancedScores: [Float], $startedAt: FuzzyDateInput, $completedAt: FuzzyDateInput) { SaveMediaListEntry(id: $id, mediaId: $mediaId, status: $status, score: $score, scoreRaw: $scoreRaw, progress: $progress, progressVolumes: $progressVolumes, repeat: $repeat, priority: $priority, private: $private, notes: $notes, hiddenFromStatusLists: $hiddenFromStatusLists, customLists: $customLists, advancedScores: $advancedScores, startedAt: $startedAt, completedAt: $completedAt) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "progress": 12}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "COMPLETED",
   "score": 7,
   "score100": 70,
   "progress": 12,
   "progressVolumes": null,
   "repeat": 3,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163582,
   "createdAt": 1797163424
  }
 }
}
```

### 20. L15 list activities for the media, before the no-ops

`HTTP 400` · probe token · Date: Sun, 13 Dec 2026 12:06:34 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
query ($userId: Int, $mediaId: Int, $since: Int) { Page(perPage: 50) { activities(userId: $userId, mediaId: $mediaId, type: MEDIA_LIST, createdAt_greater: $since, sort: ID_DESC) { ... on ListActivity { id status progress createdAt } } } }
```

Variables: `{"userId": <viewer-id>, "mediaId": 108444, "since": null}`

```json
{
 "errors": [
  {
   "message": "Illegal operator and value combination.",
   "status": 400
  }
 ],
 "data": {
  "Page": null
 }
}
```

### 21. L16 no-op: progress set to its current value

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:06:46 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 27

```graphql
mutation ($id: Int, $progress: Int) { SaveMediaListEntry(id: $id, progress: $progress) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "progress": 12}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "COMPLETED",
   "score": 7,
   "score100": 70,
   "progress": 12,
   "progressVolumes": null,
   "repeat": 3,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163582,
   "createdAt": 1797163424
  }
 }
}
```

### 22. L16b no-op: a save with only the id

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:06:59 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
mutation ($id: Int) { SaveMediaListEntry(id: $id) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "COMPLETED",
   "score": 7,
   "score100": 70,
   "progress": 12,
   "progressVolumes": null,
   "repeat": 3,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163582,
   "createdAt": 1797163424
  }
 }
}
```

### 23. L17 list activities for the media, after the no-ops

`HTTP 400` · probe token · Date: Sun, 13 Dec 2026 12:07:11 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 25

```graphql
query ($userId: Int, $mediaId: Int, $since: Int) { Page(perPage: 50) { activities(userId: $userId, mediaId: $mediaId, type: MEDIA_LIST, createdAt_greater: $since, sort: ID_DESC) { ... on ListActivity { id status progress createdAt } } } }
```

Variables: `{"userId": <viewer-id>, "mediaId": 108444, "since": null}`

```json
{
 "errors": [
  {
   "message": "Illegal operator and value combination.",
   "status": 400
  }
 ],
 "data": {
  "Page": null
 }
}
```

### 24. L18 score 3 then scoreRaw 80

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:07:23 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
mutation ($id: Int, $score: Float, $scoreRaw: Int) { SaveMediaListEntry(id: $id, score: $score, scoreRaw: $scoreRaw) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "score": 3, "scoreRaw": 80}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "COMPLETED",
   "score": 3,
   "score100": 30,
   "progress": 12,
   "progressVolumes": null,
   "repeat": 3,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163643,
   "createdAt": 1797163424
  }
 }
}
```

### 25. L19 scoreRaw 60 then score 2

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:07:35 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
mutation ($id: Int, $scoreRaw: Int, $score: Float) { SaveMediaListEntry(id: $id, scoreRaw: $scoreRaw, score: $score) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "scoreRaw": 60, "score": 2}`

```json
{
 "data": {
  "SaveMediaListEntry": {
   "id": 617380326,
   "mediaId": 108444,
   "status": "COMPLETED",
   "score": 2,
   "score100": 20,
   "progress": 12,
   "progressVolumes": null,
   "repeat": 3,
   "private": false,
   "notes": "probe",
   "hiddenFromStatusLists": false,
   "startedAt": {
    "year": 2026,
    "month": 12,
    "day": 1
   },
   "completedAt": {
    "year": 2026,
    "month": 12,
    "day": 13
   },
   "updatedAt": 1797163655,
   "createdAt": 1797163424
  }
 }
}
```

### 26. L20 aliases: good save first, failing save second

`HTTP 400` · probe token · Date: Sun, 13 Dec 2026 12:07:47 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
mutation ($id: Int) { ok: SaveMediaListEntry(id: $id, notes: "alias-ok-first") { id notes updatedAt } bad: SaveMediaListEntry(id: -1, notes: "alias-bad") { id } }
```

Variables: `{"id": 617380326}`

```json
{
 "errors": [
  {
   "message": "validation",
   "status": 400,
   "locations": [
    {
     "line": 1,
     "column": 103
    }
   ],
   "validation": {
    "id": [
     "The selected id is invalid."
    ]
   }
  }
 ],
 "data": {
  "ok": null,
  "bad": null
 }
}
```

### 27. L21 aliases: failing save first, good save second

`HTTP 400` · probe token · Date: Sun, 13 Dec 2026 12:07:59 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 24

```graphql
mutation ($id: Int) { bad: SaveMediaListEntry(id: -1, notes: "alias-bad") { id } ok: SaveMediaListEntry(id: $id, notes: "alias-ok-second") { id notes updatedAt } }
```

Variables: `{"id": 617380326}`

```json
{
 "errors": [
  {
   "message": "validation",
   "status": 400,
   "locations": [
    {
     "line": 1,
     "column": 23
    }
   ],
   "validation": {
    "id": [
     "The selected id is invalid."
    ]
   }
  }
 ],
 "data": {
  "bad": null,
  "ok": null
 }
}
```

### 28. L22 read the entry's notes

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:08:12 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 23

```graphql
query ($id: Int) { MediaList(id: $id) { id notes updatedAt } }
```

Variables: `{"id": 617380326}`

```json
{
 "data": {
  "MediaList": {
   "id": 617380326,
   "notes": "alias-ok-second",
   "updatedAt": 1797163679
  }
 }
}
```

### 29. L23 delete the entry

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:08:24 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
mutation ($id: Int) { DeleteMediaListEntry(id: $id) { deleted } }
```

Variables: `{"id": 617380326}`

```json
{
 "data": {
  "DeleteMediaListEntry": {
   "deleted": true
  }
 }
}
```

### 30. L24 save by the deleted id

`HTTP 400` · probe token · Date: Sun, 13 Dec 2026 12:08:36 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
mutation ($id: Int, $progress: Int) { SaveMediaListEntry(id: $id, progress: $progress) { id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt } }
```

Variables: `{"id": 617380326, "progress": 1}`

```json
{
 "errors": [
  {
   "message": "validation",
   "status": 400,
   "locations": [
    {
     "line": 1,
     "column": 39
    }
   ],
   "validation": {
    "id": [
     "The selected id is invalid."
    ]
   }
  }
 ],
 "data": {
  "SaveMediaListEntry": null
 }
}
```

### 31. L25 delete the deleted id again

`HTTP 400` · probe token · Date: Sun, 13 Dec 2026 12:08:48 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 27

```graphql
mutation ($id: Int) { DeleteMediaListEntry(id: $id) { deleted } }
```

Variables: `{"id": 617380326}`

```json
{
 "errors": [
  {
   "message": "validation",
   "status": 400,
   "locations": [
    {
     "line": 1,
     "column": 23
    }
   ],
   "validation": {
    "id": [
     "The selected id is invalid."
    ]
   }
  }
 ],
 "data": {
  "DeleteMediaListEntry": null
 }
}
```

### 32. F0 the Viewer's studio favourites

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:09:00 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
query { Viewer { favourites { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } } }
```

```json
{
 "data": {
  "Viewer": {
   "favourites": {
    "studios": {
     "edges": [],
     "pageInfo": {
      "hasNextPage": false
     }
    }
   }
  }
 }
}
```

### 33. F1 toggle studio A on

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:09:13 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 25

```graphql
mutation ($id: Int) { ToggleFavourite(studioId: $id) { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } }
```

Variables: `{"id": 4}`

```json
{
 "data": {
  "ToggleFavourite": {
   "studios": {
    "edges": [
     {
      "favouriteOrder": 2000,
      "node": {
       "id": 4,
       "name": "bones"
      }
     }
    ],
    "pageInfo": {
     "hasNextPage": false
    }
   }
  }
 }
}
```

### 34. F2 toggle studio B on

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:09:25 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
mutation ($id: Int) { ToggleFavourite(studioId: $id) { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } }
```

Variables: `{"id": 43}`

```json
{
 "data": {
  "ToggleFavourite": {
   "studios": {
    "edges": [
     {
      "favouriteOrder": 2000,
      "node": {
       "id": 4,
       "name": "bones"
      }
     },
     {
      "favouriteOrder": 2000,
      "node": {
       "id": 43,
       "name": "ufotable"
      }
     }
    ],
    "pageInfo": {
     "hasNextPage": false
    }
   }
  }
 }
}
```

### 35. F3 toggle studio C on

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:09:37 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
mutation ($id: Int) { ToggleFavourite(studioId: $id) { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } }
```

Variables: `{"id": 21}`

```json
{
 "data": {
  "ToggleFavourite": {
   "studios": {
    "edges": [
     {
      "favouriteOrder": 2000,
      "node": {
       "id": 4,
       "name": "bones"
      }
     },
     {
      "favouriteOrder": 2000,
      "node": {
       "id": 43,
       "name": "ufotable"
      }
     },
     {
      "favouriteOrder": 2000,
      "node": {
       "id": 21,
       "name": "Studio Ghibli"
      }
     }
    ],
    "pageInfo": {
     "hasNextPage": false
    }
   }
  }
 }
}
```

### 36. F4 UpdateFavouriteOrder: the whole kind, reversed, orders 0..n-1

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:09:49 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 27

```graphql
mutation ($ids: [Int], $orders: [Int]) { UpdateFavouriteOrder(studioIds: $ids, studioOrder: $orders) { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } }
```

Variables: `{"ids": [21, 43, 4], "orders": [0, 1, 2]}`

```json
{
 "data": {
  "UpdateFavouriteOrder": {
   "studios": {
    "edges": [
     {
      "favouriteOrder": 0,
      "node": {
       "id": 21,
       "name": "Studio Ghibli"
      }
     },
     {
      "favouriteOrder": 1,
      "node": {
       "id": 43,
       "name": "ufotable"
      }
     },
     {
      "favouriteOrder": 2,
      "node": {
       "id": 4,
       "name": "bones"
      }
     }
    ],
    "pageInfo": {
     "hasNextPage": false
    }
   }
  }
 }
}
```

### 37. F5 UpdateFavouriteOrder: only A and C, orders 0 and 1

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:10:02 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
mutation ($ids: [Int], $orders: [Int]) { UpdateFavouriteOrder(studioIds: $ids, studioOrder: $orders) { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } }
```

Variables: `{"ids": [4, 21], "orders": [0, 1]}`

```json
{
 "data": {
  "UpdateFavouriteOrder": {
   "studios": {
    "edges": [
     {
      "favouriteOrder": 0,
      "node": {
       "id": 4,
       "name": "bones"
      }
     },
     {
      "favouriteOrder": 1,
      "node": {
       "id": 43,
       "name": "ufotable"
      }
     },
     {
      "favouriteOrder": 1,
      "node": {
       "id": 21,
       "name": "Studio Ghibli"
      }
     }
    ],
    "pageInfo": {
     "hasNextPage": false
    }
   }
  }
 }
}
```

### 38. F6 read the studio favourites

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:10:14 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 25

```graphql
query { Viewer { favourites { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } } }
```

```json
{
 "data": {
  "Viewer": {
   "favourites": {
    "studios": {
     "edges": [
      {
       "favouriteOrder": 0,
       "node": {
        "id": 4,
        "name": "bones"
       }
      },
      {
       "favouriteOrder": 1,
       "node": {
        "id": 43,
        "name": "ufotable"
       }
      },
      {
       "favouriteOrder": 1,
       "node": {
        "id": 21,
        "name": "Studio Ghibli"
       }
      }
     ],
     "pageInfo": {
      "hasNextPage": false
     }
    }
   }
  }
 }
}
```

### 39. F7 toggle studio A again

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:10:26 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
mutation ($id: Int) { ToggleFavourite(studioId: $id) { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } }
```

Variables: `{"id": 4}`

```json
{
 "data": {
  "ToggleFavourite": {
   "studios": {
    "edges": [
     {
      "favouriteOrder": 1,
      "node": {
       "id": 43,
       "name": "ufotable"
      }
     },
     {
      "favouriteOrder": 1,
      "node": {
       "id": 21,
       "name": "Studio Ghibli"
      }
     }
    ],
    "pageInfo": {
     "hasNextPage": false
    }
   }
  }
 }
}
```

### 40. S0 names and titles as set (ROMAJI_WESTERN, ENGLISH)

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:10:38 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 24

```graphql
query { luffy: Character(id: 40) { name { first middle last full native userPreferred } } miyazaki: Staff(id: 96870) { name { first middle last full native userPreferred } } joeJThomas: Staff(id: 103009) { name { first middle last full native userPreferred } } noEnglish: Media(id: 107704) { title { romaji english native userPreferred } } withEnglish: Media(id: 108444) { title { romaji english native userPreferred } } }
```

```json
{
 "data": {
  "luffy": {
   "name": {
    "first": "Luffy",
    "middle": "D.",
    "last": "Monkey",
    "full": "Luffy Monkey",
    "native": "モンキー・D・ルフィ",
    "userPreferred": "Luffy D. Monkey"
   }
  },
  "miyazaki": {
   "name": {
    "first": "Hayao",
    "middle": null,
    "last": "Miyazaki",
    "full": "Hayao Miyazaki",
    "native": "宮崎駿",
    "userPreferred": "Hayao Miyazaki"
   }
  },
  "joeJThomas": {
   "name": {
    "first": "Joe",
    "middle": "J.",
    "last": "Thomas",
    "full": "Joe Thomas",
    "native": null,
    "userPreferred": "Joe J. Thomas"
   }
  },
  "noEnglish": {
   "title": {
    "romaji": "Kawaki wo Ameku",
    "english": null,
    "native": "カワキヲアメク",
    "userPreferred": "Kawaki wo Ameku"
   }
  },
  "withEnglish": {
   "title": {
    "romaji": "Try Knights",
    "english": "Try Knights",
    "native": "トライナイツ",
    "userPreferred": "Try Knights"
   }
  }
 }
}
```

### 41. S1 staffNameLanguage ROMAJI

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:10:50 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 23

```graphql
mutation ($t: UserTitleLanguage, $s: UserStaffNameLanguage) { UpdateUser(titleLanguage: $t, staffNameLanguage: $s) { options { titleLanguage staffNameLanguage } } }
```

Variables: `{"s": "ROMAJI"}`

```json
{
 "data": {
  "UpdateUser": {
   "options": {
    "titleLanguage": "ENGLISH",
    "staffNameLanguage": "ROMAJI"
   }
  }
 }
}
```

### 42. S2 names under ROMAJI

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:11:03 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 20

```graphql
query { luffy: Character(id: 40) { name { first middle last full native userPreferred } } miyazaki: Staff(id: 96870) { name { first middle last full native userPreferred } } joeJThomas: Staff(id: 103009) { name { first middle last full native userPreferred } } }
```

```json
{
 "data": {
  "luffy": {
   "name": {
    "first": "Luffy",
    "middle": "D.",
    "last": "Monkey",
    "full": "Monkey Luffy",
    "native": "モンキー・D・ルフィ",
    "userPreferred": "Monkey D. Luffy"
   }
  },
  "miyazaki": {
   "name": {
    "first": "Hayao",
    "middle": null,
    "last": "Miyazaki",
    "full": "Miyazaki Hayao",
    "native": "宮崎駿",
    "userPreferred": "Miyazaki Hayao"
   }
  },
  "joeJThomas": {
   "name": {
    "first": "Joe",
    "middle": "J.",
    "last": "Thomas",
    "full": "Thomas Joe",
    "native": null,
    "userPreferred": "Joe J. Thomas"
   }
  }
 }
}
```

### 43. S1 staffNameLanguage NATIVE

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:11:15 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 19

```graphql
mutation ($t: UserTitleLanguage, $s: UserStaffNameLanguage) { UpdateUser(titleLanguage: $t, staffNameLanguage: $s) { options { titleLanguage staffNameLanguage } } }
```

Variables: `{"s": "NATIVE"}`

```json
{
 "data": {
  "UpdateUser": {
   "options": {
    "titleLanguage": "ENGLISH",
    "staffNameLanguage": "NATIVE"
   }
  }
 }
}
```

### 44. S2 names under NATIVE

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:11:27 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 27

```graphql
query { luffy: Character(id: 40) { name { first middle last full native userPreferred } } miyazaki: Staff(id: 96870) { name { first middle last full native userPreferred } } joeJThomas: Staff(id: 103009) { name { first middle last full native userPreferred } } }
```

```json
{
 "data": {
  "luffy": {
   "name": {
    "first": "Luffy",
    "middle": "D.",
    "last": "Monkey",
    "full": "Monkey Luffy",
    "native": "モンキー・D・ルフィ",
    "userPreferred": "モンキー・D・ルフィ"
   }
  },
  "miyazaki": {
   "name": {
    "first": "Hayao",
    "middle": null,
    "last": "Miyazaki",
    "full": "Miyazaki Hayao",
    "native": "宮崎駿",
    "userPreferred": "宮崎駿"
   }
  },
  "joeJThomas": {
   "name": {
    "first": "Joe",
    "middle": "J.",
    "last": "Thomas",
    "full": "Thomas Joe",
    "native": null,
    "userPreferred": "Joe J. Thomas"
   }
  }
 }
}
```

### 45. C1 is the throwaway media in the Library?

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:11:39 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
query ($id: Int) { Media(id: $id) { mediaListEntry { id } } }
```

Variables: `{"id": 108444}`

```json
{
 "data": {
  "Media": {
   "mediaListEntry": null
  }
 }
}
```

### 46. C3 the studio favourites now

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:11:51 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 25

```graphql
query { Viewer { favourites { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } } }
```

```json
{
 "data": {
  "Viewer": {
   "favourites": {
    "studios": {
     "edges": [
      {
       "favouriteOrder": 1,
       "node": {
        "id": 43,
        "name": "ufotable"
       }
      },
      {
       "favouriteOrder": 1,
       "node": {
        "id": 21,
        "name": "Studio Ghibli"
       }
      }
     ],
     "pageInfo": {
      "hasNextPage": false
     }
    }
   }
  }
 }
}
```

### 47. C4 toggle throwaway studio 43 off

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:12:03 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 24

```graphql
mutation ($id: Int) { ToggleFavourite(studioId: $id) { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } }
```

Variables: `{"id": 43}`

```json
{
 "data": {
  "ToggleFavourite": {
   "studios": {
    "edges": [
     {
      "favouriteOrder": 1,
      "node": {
       "id": 21,
       "name": "Studio Ghibli"
      }
     }
    ],
    "pageInfo": {
     "hasNextPage": false
    }
   }
  }
 }
}
```

### 48. C4 toggle throwaway studio 21 off

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:12:15 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 23

```graphql
mutation ($id: Int) { ToggleFavourite(studioId: $id) { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } }
```

Variables: `{"id": 21}`

```json
{
 "data": {
  "ToggleFavourite": {
   "studios": {
    "edges": [],
    "pageInfo": {
     "hasNextPage": false
    }
   }
  }
 }
}
```

### 49. C6 the studio favourites after clean-up

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:12:28 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
query { Viewer { favourites { studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } } } } }
```

```json
{
 "data": {
  "Viewer": {
   "favourites": {
    "studios": {
     "edges": [],
     "pageInfo": {
      "hasNextPage": false
     }
    }
   }
  }
 }
}
```

### 50. C7 restore titleLanguage and staffNameLanguage

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:12:40 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
mutation ($t: UserTitleLanguage, $s: UserStaffNameLanguage) { UpdateUser(titleLanguage: $t, staffNameLanguage: $s) { options { titleLanguage staffNameLanguage } } }
```

Variables: `{"t": "ENGLISH", "s": "ROMAJI_WESTERN"}`

```json
{
 "data": {
  "UpdateUser": {
   "options": {
    "titleLanguage": "ENGLISH",
    "staffNameLanguage": "ROMAJI_WESTERN"
   }
  }
 }
}
```

### 51. C8 the probe's list activities for the media

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:12:52 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 27

```graphql
query ($userId: Int, $mediaId: Int, $since: Int) { Page(perPage: 50) { activities(userId: $userId, mediaId: $mediaId, type: MEDIA_LIST, createdAt_greater: $since, sort: ID_DESC) { ... on ListActivity { id status progress createdAt } } } }
```

Variables: `{"userId": <viewer-id>, "mediaId": 108444, "since": 1797163279}`

```json
{
 "data": {
  "Page": {
   "activities": [
    {
     "id": 1224696967,
     "status": "rewatched",
     "progress": "12",
     "createdAt": 1797163582
    },
    {
     "id": 1224696858,
     "status": "rewatched episode",
     "progress": "1",
     "createdAt": 1797163570
    },
    {
     "id": 1224696752,
     "status": "rewatched",
     "progress": "12",
     "createdAt": 1797163558
    },
    {
     "id": 1224696519,
     "status": "completed",
     "progress": null,
     "createdAt": 1797163533
    },
    {
     "id": 1224696402,
     "status": "watched episode",
     "progress": "1",
     "createdAt": 1797163521
    },
    {
     "id": 1224696294,
     "status": "completed",
     "progress": null,
     "createdAt": 1797163509
    },
    {
     "id": 1224695513,
     "status": "plans to watch",
     "progress": null,
     "createdAt": 1797163424
    }
   ]
  }
 }
}
```

### 52. C9 delete list activity 1224696967

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:13:04 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
mutation ($id: Int) { DeleteActivity(id: $id) { deleted } }
```

Variables: `{"id": 1224696967}`

```json
{
 "data": {
  "DeleteActivity": {
   "deleted": true
  }
 }
}
```

### 53. C9 delete list activity 1224696858

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:13:16 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 25

```graphql
mutation ($id: Int) { DeleteActivity(id: $id) { deleted } }
```

Variables: `{"id": 1224696858}`

```json
{
 "data": {
  "DeleteActivity": {
   "deleted": true
  }
 }
}
```

### 54. C9 delete list activity 1224696752

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:13:28 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
mutation ($id: Int) { DeleteActivity(id: $id) { deleted } }
```

Variables: `{"id": 1224696752}`

```json
{
 "data": {
  "DeleteActivity": {
   "deleted": true
  }
 }
}
```

### 55. C9 delete list activity 1224696519

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:13:41 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
mutation ($id: Int) { DeleteActivity(id: $id) { deleted } }
```

Variables: `{"id": 1224696519}`

```json
{
 "data": {
  "DeleteActivity": {
   "deleted": true
  }
 }
}
```

### 56. C9 delete list activity 1224696402

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:13:53 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 27

```graphql
mutation ($id: Int) { DeleteActivity(id: $id) { deleted } }
```

Variables: `{"id": 1224696402}`

```json
{
 "data": {
  "DeleteActivity": {
   "deleted": true
  }
 }
}
```

### 57. C9 delete list activity 1224696294

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:14:05 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
mutation ($id: Int) { DeleteActivity(id: $id) { deleted } }
```

Variables: `{"id": 1224696294}`

```json
{
 "data": {
  "DeleteActivity": {
   "deleted": true
  }
 }
}
```

### 58. C9 delete list activity 1224695513

`HTTP 200` · probe token · Date: Sun, 13 Dec 2026 12:14:17 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 25

```graphql
mutation ($id: Int) { DeleteActivity(id: $id) { deleted } }
```

Variables: `{"id": 1224695513}`

```json
{
 "data": {
  "DeleteActivity": {
   "deleted": true
  }
 }
}
```

