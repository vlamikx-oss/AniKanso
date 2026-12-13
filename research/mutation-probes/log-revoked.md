# Mutation probe log: the revoked token

Every request and response; the token and the Viewer's id and name are redacted.

### 1. X1 Viewer with the revoked token

`HTTP 400` · probe token · Date: Sun, 13 Dec 2026 12:19:33 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 29

```graphql
query { Viewer { id } }
```

```json
{
 "data": null,
 "errors": [
  {
   "message": "Invalid token",
   "status": 400
  }
 ]
}
```

### 2. X2 public Media with the revoked token

`HTTP 400` · probe token · Date: Sun, 13 Dec 2026 12:19:38 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 28

```graphql
query { Media(id: 1) { id } }
```

```json
{
 "data": null,
 "errors": [
  {
   "message": "Invalid token",
   "status": 400
  }
 ]
}
```

### 3. X3 Viewer with no token

`HTTP 401` · no token · Date: Sun, 13 Dec 2026 12:19:43 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 27

```graphql
query { Viewer { id } }
```

```json
{
 "errors": [
  {
   "message": "Unauthorized.",
   "status": 401,
   "locations": [
    {
     "line": 1,
     "column": 9
    }
   ]
  }
 ],
 "data": {
  "Viewer": null
 }
}
```

### 4. X4 Viewer with a malformed token

`HTTP 400` · another token · Date: Sun, 13 Dec 2026 12:19:48 GMT · X-RateLimit-Limit: 30 · X-RateLimit-Remaining: 26

```graphql
query { Viewer { id } }
```

```json
{
 "data": null,
 "errors": [
  {
   "message": "Invalid token",
   "status": 400
  }
 ]
}
```

