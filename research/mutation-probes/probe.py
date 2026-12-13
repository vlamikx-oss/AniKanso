#!/usr/bin/env python3
"""Signed-in probes of AniList's mutations, for the wayfinder ticket
"Verify AniList mutation behaviour with a token". Throwaway: this branch is never merged.

    probe.py main MEDIA_ID    every probe, on a throwaway Library entry and throwaway studio favourites;
                              undoes everything it changed, even when a probe fails
    probe.py revoked          after the token is revoked on AniList: how a refused token answers

The token is read from ~/.config/anikanso/probe-token (or $PROBE_TOKEN_FILE). It is sent only to
graphql.anilist.co, never printed and never written to the log; the Viewer's id and name are replaced in the log.
Every request and response goes to log.md (log-revoked.md for `revoked`), what each probe found to facts.json.
Requests are paced ($PROBE_PACE seconds before each, 12 by default: five a minute).
"""
import base64
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

URL = "https://graphql.anilist.co"
HERE = Path(__file__).resolve().parent
TOKEN_FILE = Path(os.environ.get("PROBE_TOKEN_FILE", Path.home() / ".config/anikanso/probe-token"))
PACE = float(os.environ.get("PROBE_PACE", "12"))
LOG_FILE = HERE / "log.md"
FACTS_FILE = HERE / "facts.json"

# Throwaway studio favourites: bones, ufotable, Studio Ghibli, MAPPA, MADHOUSE, Kyoto Animation.
# The first three the Viewer hasn't favourited are used.
STUDIO_CANDIDATES = [4, 43, 21, 569, 11, 2]
NAME = "name { first middle last full native userPreferred }"
# Character 40 Monkey D. Luffy (middle "D."), staff 96870 Hayao Miyazaki (Japanese), staff 103009 Joe J. Thomas
# (English, middle "J."). Media 107704 Kawaki wo Ameku has no English title; 108444 Try Knights has one.
NAME_FIELDS = (f"luffy: Character(id: 40) {{ {NAME} }} miyazaki: Staff(id: 96870) {{ {NAME} }} "
               f"joeJThomas: Staff(id: 103009) {{ {NAME} }}")
TITLE = "title { romaji english native userPreferred }"
TITLE_FIELDS = f"noEnglish: Media(id: 107704) {{ {TITLE} }} withEnglish: Media(id: 108444) {{ {TITLE} }}"
NAMES_QUERY = f"query {{ {NAME_FIELDS} }}"
TITLES_QUERY = f"query {{ {TITLE_FIELDS} }}"

ENTRY = ("id mediaId status score score100: score(format: POINT_100) progress progressVolumes repeat private notes "
         "hiddenFromStatusLists startedAt { year month day } completedAt { year month day } updatedAt createdAt")
TYPES = {"id": "Int", "mediaId": "Int", "status": "MediaListStatus", "score": "Float", "scoreRaw": "Int",
         "progress": "Int", "progressVolumes": "Int", "repeat": "Int", "priority": "Int", "private": "Boolean",
         "notes": "String", "hiddenFromStatusLists": "Boolean", "customLists": "[String]",
         "advancedScores": "[Float]", "startedAt": "FuzzyDateInput", "completedAt": "FuzzyDateInput"}


def save_doc(keys):
    """A save that declares and passes only `keys`, in that order: the other arguments are absent from the document."""
    decl = ", ".join(f"${k}: {TYPES[k]}" for k in keys)
    args = ", ".join(f"{k}: ${k}" for k in keys)
    return f"mutation ({decl}) {{ SaveMediaListEntry({args}) {{ {ENTRY} }} }}"


# What Apollo Kotlin sends: every argument declared and passed, the variables map holding only the present ones.
FULL_SAVE = save_doc(list(TYPES))
FAV_CONN = "studios(page: 1, perPage: 50) { edges { favouriteOrder node { id name } } pageInfo { hasNextPage } }"
VIEWER_FAVS = f"query {{ Viewer {{ favourites {{ {FAV_CONN} }} }} }}"
VIEWER_QUERY = ("query { Viewer { id name options { titleLanguage staffNameLanguage displayAdultContent "
                "activityMergeTime disabledListActivity { type disabled } } mediaListOptions { scoreFormat } } }")
ACTIVITIES = ("query ($userId: Int, $mediaId: Int, $since: Int) { Page(perPage: 50) { activities(userId: $userId, "
              "mediaId: $mediaId, type: MEDIA_LIST, createdAt_greater: $since, sort: ID_DESC) { "
              "... on ListActivity { id status progress createdAt } } } }")


class Resp:
    def __init__(self, status, headers, body):
        self.status, self.headers, self.body = status, headers, body

    @property
    def d(self):
        return (self.body.get("data") if isinstance(self.body, dict) else None) or {}

    @property
    def errors(self):
        return self.body.get("errors") if isinstance(self.body, dict) else None

    def brief(self):
        """Status, data and errors, for facts.json."""
        return {"http": self.status, "data": self.body.get("data") if isinstance(self.body, dict) else None,
                "errors": self.errors}


class Probe:
    def __init__(self, token, log_file=None):
        self.token = token
        self.log_file = log_file or LOG_FILE
        self.entries = []          # log entries, rewritten whole after each request so redaction covers them all
        self.subs = []             # (regex, replacement) for the Viewer's id and name, added once known
        self.facts = json.loads(FACTS_FILE.read_text()) if FACTS_FILE.exists() else {}
        self.n = 0

    # -- logging ---------------------------------------------------------------------------------------------
    def redact(self, text, quoted=False):
        """quoted: the Viewer's id becomes a JSON string, so facts.json stays valid JSON."""
        if self.token:
            text = text.replace(self.token, "<token>")
        for pattern, repl in self.subs:
            text = pattern.sub(f'"{repl}"' if quoted and repl == "<viewer-id>" else repl, text)
        return text

    def flush(self):
        self.log_file.write_text(self.redact("# Mutation probe log\n\nEvery request and response; the token and the "
                                        "Viewer's id and name are redacted.\n\n" + "".join(self.entries)))
        FACTS_FILE.write_text(self.redact(json.dumps(self.facts, indent=1, ensure_ascii=False), quoted=True) + "\n")

    def note(self, text):
        self.entries.append(f"> {text}\n\n")
        print(self.redact(text), flush=True)
        self.flush()

    # -- requests --------------------------------------------------------------------------------------------
    def gql(self, label, query, variables=None, *, token="viewer", pace=True):
        """One request. `token`: "viewer" for the probe token, None for none, or another string to send."""
        bearer = self.token if token == "viewer" else token
        payload = {"query": query}
        if variables is not None:
            payload["variables"] = variables
        data = json.dumps(payload).encode()
        headers = {"Content-Type": "application/json", "Accept": "application/json", "User-Agent": "anikanso-probe"}
        if bearer:
            headers["Authorization"] = f"Bearer {bearer}"
        for attempt in (1, 2):
            if pace:
                time.sleep(PACE)
            req = urllib.request.Request(URL, data=data, headers=headers, method="POST")
            try:
                with urllib.request.urlopen(req, timeout=30) as r:
                    status, hdrs, raw = r.status, r.headers, r.read()
            except urllib.error.HTTPError as e:
                status, hdrs, raw = e.code, e.headers, e.read()
            if status == 429 and attempt == 1:
                wait = int(hdrs.get("Retry-After") or 60) + 2
                self.note(f"429 on '{label}': waiting {wait} s, then one retry")
                time.sleep(wait)
                continue
            break
        try:
            body = json.loads(raw)
        except ValueError:
            body = {"_raw": raw.decode(errors="replace")[:2000]}
        keep = {k: hdrs.get(k) for k in ("Date", "X-RateLimit-Limit", "X-RateLimit-Remaining", "Retry-After",
                                         "X-RateLimit-Reset") if hdrs.get(k)}
        self.n += 1
        auth = {"viewer": "probe token", None: "no token"}.get(token, "another token")
        self.entries.append(
            f"### {self.n}. {label}\n\n`HTTP {status}` · {auth} · " +
            " · ".join(f"{k}: {v}" for k, v in keep.items()) +
            f"\n\n```graphql\n{query}\n```\n\n" +
            (f"Variables: `{json.dumps(variables, ensure_ascii=False)}`\n\n" if variables is not None else "") +
            f"```json\n{json.dumps(body, indent=1, ensure_ascii=False)}\n```\n\n")
        print(f"{self.n:3}. HTTP {status}  {label}", flush=True)
        self.flush()
        return Resp(status, keep, body)

    def save(self, label, variables, keys=None):
        """A save with only `keys` in the document (default: Apollo's shape, every argument declared)."""
        r = self.gql(label, save_doc(keys) if keys else FULL_SAVE, variables)
        return r, r.d.get("SaveMediaListEntry")


def diff(before, after):
    """Fields that changed between two entries, updatedAt and createdAt aside."""
    if not before or not after:
        return None
    return {k: [before.get(k), after.get(k)] for k in after
            if k not in ("updatedAt", "createdAt") and before.get(k) != after.get(k)}


def same(before, after, keys):
    return {k: (before or {}).get(k) == (after or {}).get(k) for k in keys}


def jwt_shape(token):
    """Claim names and the shape of their values; never the values. Returns (shape, payload kept in memory)."""
    parts = token.split(".")
    if len(parts) != 3:
        return {"isJwt": False, "parts": len(parts)}, {}

    def decode(part):
        return json.loads(base64.urlsafe_b64decode(part + "=" * (-len(part) % 4)))

    header, payload = decode(parts[0]), decode(parts[1])

    def shape(name, value):
        if isinstance(value, bool):
            return "boolean"
        if isinstance(value, (int, float)):
            return "number (Unix seconds)" if name in ("exp", "iat", "nbf") else f"number ({type(value).__name__})"
        if isinstance(value, str):
            return "string of digits" if value.isdigit() else f"string ({len(value)} chars)"
        if isinstance(value, list):
            kinds = sorted({type(v).__name__ for v in value})
            return f"list of {len(value)} ({', '.join(kinds) or 'empty'})"
        return type(value).__name__

    out = {"isJwt": True, "header": {k: (v if k in ("alg", "typ") else shape(k, v)) for k, v in header.items()},
           "claims": {k: shape(k, v) for k, v in payload.items()}}
    if isinstance(payload.get("exp"), (int, float)) and isinstance(payload.get("iat"), (int, float)):
        out["lifetimeDays"] = round((payload["exp"] - payload["iat"]) / 86400, 2)
    if isinstance(payload.get("exp"), (int, float)):
        out["expiresInDaysFromNow"] = round((payload["exp"] - time.time()) / 86400, 2)
    if "aud" in payload:
        out["audIsClient"] = next((c for c in ("59839", "59840") if str(payload["aud"]) == c), "neither")
    return out, payload


def read_token():
    if not TOKEN_FILE.exists():
        sys.exit(f"No token at {TOKEN_FILE}: see the ticket's checklist, step 1.")
    token = TOKEN_FILE.read_text().strip()
    if not token:
        sys.exit(f"{TOKEN_FILE} is empty.")
    return token


# ---------------------------------------------------------------------------------------------------------------
def run_main(media_id):
    p = Probe(read_token())
    f = p.facts.setdefault("main", {})
    f["started"] = datetime.now(timezone.utc).isoformat(timespec="seconds")
    since = int(time.time()) - 120
    f["jwt"], payload = jwt_shape(p.token)

    v = p.gql("Viewer and its options", VIEWER_QUERY, pace=False)
    viewer = v.d.get("Viewer")
    if not viewer:
        p.note("The token was refused, or Viewer failed: nothing was changed. Stopping.")
        sys.exit(1)
    vid, vname = viewer["id"], viewer["name"]
    p.subs = [(re.compile(rf"(?<![0-9]){vid}(?![0-9])"), "<viewer-id>"), (re.compile(re.escape(vname)), "<viewer-name>")]
    if payload:
        f["jwt"]["subIsViewerId"] = str(payload.get("sub")) == str(vid)
    opts = viewer["options"]
    f["viewer"] = {"options": opts, "scoreFormat": viewer["mediaListOptions"]["scoreFormat"]}

    # Rate headers with a token: back to back, one field, three aliased fields, one field.
    rates = [p.gql("Rate: 1 field", "query { Viewer { id } }", pace=False),
             p.gql("Rate: 3 aliased fields", "query { a: Viewer { id } b: Viewer { id } c: Viewer { id } }",
                   pace=False),
             p.gql("Rate: 1 field", "query { Viewer { id } }", pace=False)]
    rem = [int(r.headers.get("X-RateLimit-Remaining", -1)) for r in rates]
    f["rateWithToken"] = {"limit": rates[0].headers.get("X-RateLimit-Limit"), "remaining": rem,
                          "costOf3AliasedFields": rem[0] - rem[1], "costOf1Field": rem[1] - rem[2]}

    m = p.gql("The throwaway media", "query ($id: Int) { Media(id: $id) { id type format status episodes "
              "chapters isAdult title { userPreferred } mediaListEntry { id } } }", {"id": media_id})
    media = m.d.get("Media")
    if not media:
        p.note(f"Media {media_id} wasn't found: nothing was changed. Stopping.")
        sys.exit(1)
    if media["mediaListEntry"] or media["isAdult"]:
        p.note(f"Media {media_id} is already in the Library, or adult: nothing was changed. Name another media.")
        sys.exit(1)
    total = media["episodes"] if media["type"] == "ANIME" else media["chapters"]
    f["media"] = {"id": media_id, "type": media["type"], "status": media["status"], "total": total}

    state = {"entry": None, "deleted": False, "studios": [], "origStudios": None, "reordered": False,
             "settings": None}
    try:
        library_probes(p, f, vid, media_id, total, state)
        favourite_probes(p, f, state)
        settings_probes(p, f, opts, state)
    except Exception as e:  # noqa: BLE001 - every failure still runs the clean-up below
        p.note(f"A probe failed ({type(e).__name__}: {e}); cleaning up.")
        f["failure"] = f"{type(e).__name__}: {e}"
    finally:
        cleanup(p, f, vid, media_id, since, state)
        f["finished"] = datetime.now(timezone.utc).isoformat(timespec="seconds")
        p.flush()
    print(f"\nDone: {p.n} requests. Log: {LOG_FILE}\nFacts: {FACTS_FILE}")


def library_probes(p, f, vid, mid, total, state):
    L = f.setdefault("library", {})
    # A save by mediaId, with no id and no entry: does it create one?
    r, e = p.save("L1 create: save by mediaId, no id, no entry", {"mediaId": mid, "status": "PLANNING"},
                  ["mediaId", "status"])
    L["createByMediaId"] = r.brief()
    if not e:
        raise RuntimeError("the first save created no entry")
    state["entry"] = eid = e["id"]

    r, e2 = p.save("L2 PLANNING → CURRENT", {"id": eid, "status": "CURRENT"}, ["id", "status"])
    L["planningToCurrent"] = diff(e, e2)

    base_keys = ["id", "progress", "scoreRaw", "notes", "startedAt", "completedAt", "repeat"]
    r, base = p.save("L3 baseline: progress, scoreRaw, notes, both dates, repeat",
                     {"id": eid, "progress": 2, "scoreRaw": 70, "notes": "probe", "repeat": 1,
                      "startedAt": {"year": 2026, "month": 12, "day": 1},
                      "completedAt": {"year": 2026, "month": 12, "day": 2}}, base_keys)
    L["baseline"] = base
    kept = ["status", "score100", "notes", "startedAt", "completedAt", "repeat"]

    r, e4 = p.save("L4 omitted arguments: only id and progress in the document", {"id": eid, "progress": 3},
                   ["id", "progress"])
    L["omittedFromDocumentKept"] = same(base, e4, kept)
    r, e5 = p.save("L5 omitted arguments: every argument declared, variables hold only id and progress",
                   {"id": eid, "progress": 4})
    L["omittedFromVariablesKept"] = same(base, e5, kept)

    r, e6 = p.save("L6 explicit null completedAt (variables)", {"id": eid, "completedAt": None})
    L["explicitNullCompletedAt"] = {"completedAt": (e6 or {}).get("completedAt"),
                                    "startedAtKept": same(base, e6, ["startedAt"])["startedAt"]}
    no_date = {"year": None, "month": None, "day": None}
    clear = None  # the completedAt value that clears it: explicit null, or else an all-null FuzzyDate
    if (e6 or {}).get("completedAt") not in (None, no_date):
        clear = no_date
        r, e6b = p.save("L6b all-null FuzzyDate completedAt", {"id": eid, "completedAt": no_date})
        L["allNullFuzzyDateCompletedAt"] = (e6b or {}).get("completedAt")

    r, e7 = p.save("L7 save by mediaId, no id, entry exists", {"mediaId": mid, "progress": 5})
    L["upsertByMediaId"] = {"sameId": (e7 or {}).get("id") == eid, "progress": (e7 or {}).get("progress"),
                            "kept": same(e5, e7, ["status", "score100", "notes", "startedAt", "repeat"]),
                            "brief": r.brief() if not e7 else None}

    rw = L.setdefault("rewrites", {})
    if total:
        r, e8 = p.save(f"L8 CURRENT, progress reaches the total ({total})", {"id": eid, "progress": total})
        rw["currentProgressReachesTotal"] = diff(e7, e8)
    r, e9 = p.save("L9 reset: CURRENT, progress 1, no completedAt",
                   {"id": eid, "status": "CURRENT", "progress": 1, "completedAt": clear})
    rw["resetState"] = e9
    r, e10 = p.save("L10 CURRENT → COMPLETED with no completedAt", {"id": eid, "status": "COMPLETED"})
    rw["currentToCompleted"] = diff(e9, e10)
    r, e11 = p.save("L11 COMPLETED → REPEATING, progress 1", {"id": eid, "status": "REPEATING", "progress": 1})
    rw["completedToRepeating"] = diff(e10, e11)
    r, e12 = p.save("L12 REPEATING → COMPLETED", {"id": eid, "status": "COMPLETED"})
    rw["repeatingToCompleted"] = diff(e11, e12)
    r, e13 = p.save("L13 COMPLETED → REPEATING, progress 1 (again)", {"id": eid, "status": "REPEATING",
                                                                         "progress": 1})
    rw["completedToRepeatingAgain"] = diff(e12, e13)
    last = e13
    if total:
        r, e14 = p.save(f"L14 REPEATING, progress reaches the total ({total})", {"id": eid, "progress": total})
        rw["repeatingProgressReachesTotal"] = diff(e13, e14)
        last = e14 or e13

    # A save that changes nothing: updatedAt, and list activity.
    noop = L.setdefault("noOpSave", {})
    a1 = p.gql("L15 list activities for the media, before the no-ops", ACTIVITIES,
               {"userId": vid, "mediaId": mid, "since": None})
    before = (a1.d.get("Page") or {}).get("activities") or []
    r, e16 = p.save("L16 no-op: progress set to its current value", {"id": eid, "progress": last["progress"]},
                    ["id", "progress"])
    r, e16b = p.save("L16b no-op: a save with only the id", {"id": eid}, ["id"])
    a2 = p.gql("L17 list activities for the media, after the no-ops", ACTIVITIES,
               {"userId": vid, "mediaId": mid, "since": None})
    after = (a2.d.get("Page") or {}).get("activities") or []
    noop.update({"updatedAtBefore": last.get("updatedAt"), "updatedAtAfterSameValue": (e16 or {}).get("updatedAt"),
                 "updatedAtAfterIdOnly": (e16b or {}).get("updatedAt"), "changed": diff(last, e16),
                 "activitiesBefore": before, "activitiesAfter": after})

    # score and scoreRaw together, in both orders.
    sc = L.setdefault("scoreAndScoreRaw", {})
    r, e18 = p.save("L18 score 3 then scoreRaw 80", {"id": eid, "score": 3, "scoreRaw": 80},
                    ["id", "score", "scoreRaw"])
    sc["score3ThenScoreRaw80"] = {"score": (e18 or {}).get("score"), "score100": (e18 or {}).get("score100"),
                                  "brief": r.brief() if not e18 else None}
    r, e19 = p.save("L19 scoreRaw 60 then score 2", {"id": eid, "scoreRaw": 60, "score": 2},
                    ["id", "scoreRaw", "score"])
    sc["scoreRaw60ThenScore2"] = {"score": (e19 or {}).get("score"), "score100": (e19 or {}).get("score100"),
                                  "brief": r.brief() if not e19 else None}

    # Aliased saves with a failing sibling, in both orders.
    al = L.setdefault("aliasWithFailingSibling", {})
    r = p.gql("L20 aliases: good save first, failing save second",
              'mutation ($id: Int) { ok: SaveMediaListEntry(id: $id, notes: "alias-ok-first") { id notes updatedAt } '
              'bad: SaveMediaListEntry(id: -1, notes: "alias-bad") { id } }', {"id": eid})
    al["goodFirst"] = r.brief()
    r = p.gql("L21 aliases: failing save first, good save second",
              'mutation ($id: Int) { bad: SaveMediaListEntry(id: -1, notes: "alias-bad") { id } '
              'ok: SaveMediaListEntry(id: $id, notes: "alias-ok-second") { id notes updatedAt } }', {"id": eid})
    al["badFirst"] = r.brief()
    r = p.gql("L22 read the entry's notes", "query ($id: Int) { MediaList(id: $id) { id notes updatedAt } }",
              {"id": eid})
    al["notesAfter"] = (r.d.get("MediaList") or {}).get("notes")

    # A deleted id.
    dl = L.setdefault("deletedId", {})
    r = p.gql("L23 delete the entry", "mutation ($id: Int) { DeleteMediaListEntry(id: $id) { deleted } }", {"id": eid})
    dl["delete"] = r.brief()
    state["deleted"] = bool((r.d.get("DeleteMediaListEntry") or {}).get("deleted"))
    r, e24 = p.save("L24 save by the deleted id", {"id": eid, "progress": 1}, ["id", "progress"])
    dl["saveByDeletedId"] = r.brief()
    if e24:  # it came back: delete it again in the clean-up
        state["entry"], state["deleted"] = e24["id"], False
    r = p.gql("L25 delete the deleted id again",
              "mutation ($id: Int) { DeleteMediaListEntry(id: $id) { deleted } }", {"id": eid})
    dl["deleteAgain"] = r.brief()


def studio_ids(resp_conn):
    return [(e["node"]["id"], e["favouriteOrder"]) for e in (resp_conn or {}).get("edges") or []]


def favourite_probes(p, f, state):
    F = f.setdefault("favourites", {})
    r = p.gql("F0 the Viewer's studio favourites", VIEWER_FAVS)
    conn = r.d["Viewer"]["favourites"]["studios"]
    if conn["pageInfo"]["hasNextPage"]:
        F["skipped"] = "over 50 studio favourites"
        return
    orig = studio_ids(conn)
    state["origStudios"] = orig
    F["originalCount"] = len(orig)
    a, b, c = [s for s in STUDIO_CANDIDATES if s not in {i for i, _ in orig}][:3]
    toggle = "mutation ($id: Int) { ToggleFavourite(studioId: $id) { %s } }" % FAV_CONN
    for label, sid in (("F1 toggle studio A on", a), ("F2 toggle studio B on", b), ("F3 toggle studio C on", c)):
        r = p.gql(label, toggle, {"id": sid})
        state["studios"].append(sid)
        F[label] = {"studio": sid, "after": studio_ids((r.d.get("ToggleFavourite") or {}).get("studios")),
                    "errors": r.errors}
    current = F["F3 toggle studio C on"]["after"]
    order = "mutation ($ids: [Int], $orders: [Int]) { UpdateFavouriteOrder(studioIds: $ids, studioOrder: $orders) { %s } }" % FAV_CONN
    whole = [i for i, _ in reversed(current)]
    state["reordered"] = bool(orig)
    r = p.gql("F4 UpdateFavouriteOrder: the whole kind, reversed, orders 0..n-1", order,
              {"ids": whole, "orders": list(range(len(whole)))})
    F["wholeKindReversed"] = {"sent": whole, "after": studio_ids((r.d.get("UpdateFavouriteOrder") or {}).get("studios")),
                              "errors": r.errors}
    r = p.gql("F5 UpdateFavouriteOrder: only A and C, orders 0 and 1", order, {"ids": [a, c], "orders": [0, 1]})
    F["partial"] = {"sent": [a, c], "after": studio_ids((r.d.get("UpdateFavouriteOrder") or {}).get("studios")),
                    "errors": r.errors}
    r = p.gql("F6 read the studio favourites", VIEWER_FAVS)
    F["partialStored"] = studio_ids(r.d["Viewer"]["favourites"]["studios"])
    r = p.gql("F7 toggle studio A again", toggle, {"id": a})
    F["secondToggle"] = {"studio": a, "after": studio_ids((r.d.get("ToggleFavourite") or {}).get("studios")),
                         "errors": r.errors}
    F["A"], F["B"], F["C"] = a, b, c


def settings_probes(p, f, opts, state):
    S = f.setdefault("settings", {"original": {"titleLanguage": opts["titleLanguage"],
                                               "staffNameLanguage": opts["staffNameLanguage"]}})
    upd = ("mutation ($t: UserTitleLanguage, $s: UserStaffNameLanguage) { UpdateUser(titleLanguage: $t, "
           "staffNameLanguage: $s) { options { titleLanguage staffNameLanguage } } }")
    r = p.gql(f"S0 names and titles as set ({opts['staffNameLanguage']}, {opts['titleLanguage']})",
              f"query {{ {NAME_FIELDS} {TITLE_FIELDS} }}")
    S["asSet"] = r.d
    state["settings"] = dict(S["original"])
    for lang in ("ROMAJI", "ROMAJI_WESTERN", "NATIVE"):
        if lang == opts["staffNameLanguage"]:
            continue
        r = p.gql(f"S1 staffNameLanguage {lang}", upd, {"s": lang})
        S[f"set{lang}"] = r.brief()
        r = p.gql(f"S2 names under {lang}", NAMES_QUERY)
        S[f"names{lang}"] = r.d
    if opts["titleLanguage"] != "ENGLISH":
        r = p.gql("S3 titleLanguage ENGLISH", upd, {"t": "ENGLISH"})
        S["setENGLISH"] = r.brief()
        r = p.gql("S4 titles under ENGLISH", TITLES_QUERY)
        S["titlesENGLISH"] = r.d


def cleanup(p, f, vid, mid, since, state):
    C = f.setdefault("cleanup", {})

    def step(name, fn):
        try:
            C[name] = fn()
        except Exception as e:  # noqa: BLE001 - report and go on to the next step
            C[name] = f"FAILED: {type(e).__name__}: {e}"
            p.note(f"Clean-up step '{name}' failed: {e}. Undo it by hand.")

    def library():
        r = p.gql("C1 is the throwaway media in the Library?",
                  "query ($id: Int) { Media(id: $id) { mediaListEntry { id } } }", {"id": mid})
        entry = (r.d.get("Media") or {}).get("mediaListEntry")
        if not entry:
            return "no entry"
        r = p.gql("C2 delete the throwaway entry",
                  "mutation ($id: Int) { DeleteMediaListEntry(id: $id) { deleted } }", {"id": entry["id"]})
        return r.brief()

    def favourites():
        if not state["studios"] and not state["reordered"]:
            return "nothing to undo"
        r = p.gql("C3 the studio favourites now", VIEWER_FAVS)
        now = [i for i, _ in studio_ids(r.d["Viewer"]["favourites"]["studios"])]
        toggle = "mutation ($id: Int) { ToggleFavourite(studioId: $id) { %s } }" % FAV_CONN
        for sid in state["studios"]:
            if sid in now:
                p.gql(f"C4 toggle throwaway studio {sid} off", toggle, {"id": sid})
        orig = state["origStudios"] or []
        if orig:
            ids = [i for i, _ in orig]
            r = p.gql("C5 restore the original studio order",
                      "mutation ($ids: [Int], $orders: [Int]) { UpdateFavouriteOrder(studioIds: $ids, studioOrder: "
                      "$orders) { %s } }" % FAV_CONN, {"ids": ids, "orders": [o for _, o in orig]})
        r = p.gql("C6 the studio favourites after clean-up", VIEWER_FAVS)
        final = studio_ids(r.d["Viewer"]["favourites"]["studios"])
        return {"restored": [i for i, _ in final] == [i for i, _ in orig], "finalCount": len(final)}

    def settings():
        orig = state["settings"]
        if not orig:
            return "nothing to undo"
        r = p.gql("C7 restore titleLanguage and staffNameLanguage",
                  "mutation ($t: UserTitleLanguage, $s: UserStaffNameLanguage) { UpdateUser(titleLanguage: $t, "
                  "staffNameLanguage: $s) { options { titleLanguage staffNameLanguage } } }",
                  {"t": orig["titleLanguage"], "s": orig["staffNameLanguage"]})
        return {"restored": ((r.d.get("UpdateUser") or {}).get("options")) == orig}

    def activities():
        if os.environ.get("PROBE_KEEP_ACTIVITIES"):
            return "kept (PROBE_KEEP_ACTIVITIES)"
        r = p.gql("C8 the probe's list activities for the media", ACTIVITIES,
                  {"userId": vid, "mediaId": mid, "since": since})
        acts = (r.d.get("Page") or {}).get("activities") or []
        done = []
        for a in acts:
            if a and a.get("id") and a.get("createdAt", 0) >= since:
                r = p.gql(f"C9 delete list activity {a['id']}",
                          "mutation ($id: Int) { DeleteActivity(id: $id) { deleted } }", {"id": a["id"]})
                done.append((r.d.get("DeleteActivity") or {}).get("deleted"))
        return {"found": len(acts), "deleted": sum(1 for d in done if d)}

    step("library", library)
    step("favourites", favourites)
    step("settings", settings)
    step("activities", activities)


# ---------------------------------------------------------------------------------------------------------------
def run_revoked():
    p = Probe(read_token(), HERE / "log-revoked.md")
    f = p.facts.setdefault("revoked", {})
    f["at"] = datetime.now(timezone.utc).isoformat(timespec="seconds")
    r1 = p.gql("X1 Viewer with the revoked token", "query { Viewer { id } }", pace=False)
    f["viewerRevokedToken"] = r1.brief()
    if r1.d.get("Viewer"):
        p.note("The token still works: revoke it on AniList (Settings → Apps), then run this again.")
        sys.exit(1)
    f["publicMediaRevokedToken"] = p.gql("X2 public Media with the revoked token",
                                         "query { Media(id: 1) { id } }").brief()
    f["viewerNoToken"] = p.gql("X3 Viewer with no token", "query { Viewer { id } }", token=None).brief()
    f["viewerMalformedToken"] = p.gql("X4 Viewer with a malformed token", "query { Viewer { id } }",
                                      token="not-a-token").brief()
    p.flush()
    TOKEN_FILE.unlink()
    print(f"\nDone. The revoked token's file {TOKEN_FILE} is deleted.\nFacts: {FACTS_FILE}")


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "main":
        run_main(int(sys.argv[2]))
    elif len(sys.argv) == 2 and sys.argv[1] == "revoked":
        run_revoked()
    else:
        sys.exit(__doc__)
