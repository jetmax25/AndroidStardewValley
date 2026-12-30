"""Rules tests for the feedback inbox (ASV-710, after iOS SVG-566), against the Firestore emulator only.

Run: firebase/run_rules_tests.sh
"""
import base64
import json
import os
import unittest
import urllib.error
import urllib.request
import uuid

HOST = os.environ["FIRESTORE_EMULATOR_HOST"]  # set by `firebase emulators:exec`; never the live service
DOCS = "projects/demo-feedback/databases/(default)/documents"
BASE = f"http://{HOST}/v1/{DOCS}"


def call(method, url, body=None, owner=False):
    request = urllib.request.Request(url, method=method, data=None if body is None else json.dumps(body).encode())
    request.add_header("Content-Type", "application/json")
    if owner:
        request.add_header("Authorization", "Bearer owner")
    try:
        with urllib.request.urlopen(request) as response:
            return response.status, json.load(response)
    except urllib.error.HTTPError as error:
        return error.code, json.load(error)


def fields(**changes):
    values = {
        "schema": {"integerValue": "1"}, "kind": {"stringValue": "idea"}, "message": {"stringValue": "More fish"},
        "platform": {"stringValue": "android"},
        "appVersion": {"stringValue": "10.1.0 (1001)"}, "androidVersion": {"stringValue": "15"},
        "deviceModel": {"stringValue": "Google Pixel 9"}, "language": {"stringValue": "en"},
        "usageState": {"stringValue": "recorded"}, "usage": {"stringValue": "{}"},
        "farmData": {"bytesValue": base64.b64encode(b"farm").decode()},
    }
    values.update(changes)
    return {key: value for key, value in values.items() if value is not None}


def iphone_fields(**changes):
    return fields(**{"platform": None, "androidVersion": None, "iosVersion": {"stringValue": "26.1"}, **changes})


def create(values, name=None, server_time=True):
    name = name or str(uuid.uuid4()).upper()
    write = {"update": {"name": f"{DOCS}/feedback/{name}", "fields": values}, "currentDocument": {"exists": False}}
    if server_time:
        write["updateTransforms"] = [{"fieldPath": "createdAt", "setToServerValue": "REQUEST_TIME"}]
    return call("POST", f"{BASE}:commit", {"writes": [write]})[0], name


class FeedbackRules(unittest.TestCase):
    def test_valid_submission_is_accepted(self):
        self.assertEqual(create(fields())[0], 200)

    def test_the_requests_both_apps_build_are_accepted_once(self):
        """`FirestoreFeedbackSenderTest` and iOS's `FirestoreFeedbackSubmitterTests` prove each app builds its body."""
        for app in ("android", "ios"):
            with self.subTest(app):
                with open(os.path.join(os.path.dirname(__file__), f"golden_commit_{app}.json"), encoding="utf-8") as file:
                    body = json.load(file)
                self.assertEqual(call("POST", f"{BASE}:commit", body)[0], 200)
                status, answer = call("POST", f"{BASE}:commit", body)
                self.assertEqual((status, answer["error"]["status"]), (409, "ALREADY_EXISTS"), "the app counts this as already sent")

    def test_each_app_keeps_to_its_own_shape(self):
        self.assertEqual(create(iphone_fields())[0], 200)
        bad = {
            "no version of either system": fields(androidVersion=None),
            "both versions": fields(iosVersion={"stringValue": "26.1"}),
            "Android without its platform": fields(platform=None),
            "another platform": fields(platform={"stringValue": "windows"}),
            "an iPhone naming a platform": iphone_fields(platform={"stringValue": "ios"}),
            "an iPhone with no version": iphone_fields(iosVersion=None),
        }
        for reason, values in bad.items():
            with self.subTest(reason):
                self.assertEqual(create(values)[0], 403)

    def test_optional_fields(self):
        self.assertEqual(create(fields(email={"stringValue": "a@b.co"}, reportedItem={"stringValue": "Fish: Squid"}))[0], 200)
        self.assertEqual(create(fields(usage=None, usageState={"stringValue": "off"}))[0], 200)

    def test_nothing_can_be_read_changed_or_deleted(self):
        _, name = create(fields())
        self.assertEqual(call("GET", f"{BASE}/feedback/{name}", owner=True)[0], 200)
        self.assertEqual(call("GET", f"{BASE}/feedback/{name}")[0], 403)
        self.assertEqual(call("GET", f"{BASE}/feedback")[0], 403)
        self.assertEqual(call("PATCH", f"{BASE}/feedback/{name}", {"fields": fields()})[0], 403)
        self.assertEqual(call("DELETE", f"{BASE}/feedback/{name}")[0], 403)

    def test_sending_the_same_reference_twice_never_overwrites(self):
        _, name = create(fields())
        status, _ = create(fields(message={"stringValue": "changed"}), name=name)
        self.assertEqual(status, 409)
        saved = call("GET", f"{BASE}/feedback/{name}", owner=True)[1]
        self.assertEqual(saved["fields"]["message"]["stringValue"], "More fish")

    def test_malformed_submissions_are_refused(self):
        bad = {
            "unknown field": fields(admin={"booleanValue": True}),
            "missing farm data": fields(farmData=None),
            "empty message": fields(message={"stringValue": ""}),
            "long message": fields(message={"stringValue": "x" * 4001}),
            "long email": fields(email={"stringValue": "x" * 255}),
            "long usage": fields(usage={"stringValue": "x" * 60_001}),
            "unknown usage state": fields(usageState={"stringValue": "maybe"}),
            "unknown kind": fields(kind={"stringValue": "spam"}),
            "empty email": fields(email={"stringValue": ""}),
            "farm data as text": fields(farmData={"stringValue": "farm"}),
            "large farm data": fields(farmData={"bytesValue": base64.b64encode(b"x" * 700_001).decode()}),
        }
        for reason, values in bad.items():
            with self.subTest(reason):
                self.assertEqual(create(values)[0], 403)

    def test_the_client_cannot_choose_the_time(self):
        values = fields(createdAt={"timestampValue": "2020-01-01T00:00:00Z"})
        self.assertEqual(create(values, server_time=False)[0], 403)
        self.assertEqual(create(fields(), server_time=False)[0], 403)

    def test_other_collections_are_closed(self):
        self.assertEqual(call("POST", f"{BASE}/other", {"fields": fields()})[0], 403)


if __name__ == "__main__":
    unittest.main()
