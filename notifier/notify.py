import json, os
import firebase_admin
from firebase_admin import credentials, db, messaging

firebase_admin.initialize_app(
    credentials.Certificate(json.loads(os.environ["SERVICE_ACCOUNT"])),
    {"databaseURL": "https://josvexa-default-rtdb.firebaseio.com"})

movies = db.reference("movies").get() or {}
sent_ref = db.reference("notified")
sent = sent_ref.get()
published = {k: m for k, m in movies.items() if m.get("published")}

if sent is None:  # mara ya kwanza: usitume kwa movie za zamani
    sent_ref.set({"_init": True, **{k: True for k in published}})
else:
    for key, m in published.items():
        if key in sent:
            continue
        messaging.send(messaging.Message(
            topic="movies",
            notification=messaging.Notification(title="Movie mpya: " + m["title"], body="Fungua JOSVEXA MOVIES utazame."),
            android=messaging.AndroidConfig(priority="high")))
        sent_ref.child(key).set(True)
        print("Imetumwa:", m["title"])
