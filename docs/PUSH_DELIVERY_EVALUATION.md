# Push delivery: what can actually reach a locked phone

Written 13 December 2026, before writing any code. The question is narrow: a gift arrives for Ahmed
while the app is closed. What can make the phone say so, with no card, no paid tier and no secret in the
repository?

Sources are the ntfy documentation and site, read today. Where I could not confirm a number from the
primary source I say so rather than repeat it as fact.

## The constraint that decides most of it

Android has exactly two ways to wake an app that is not running:

1. **A system push channel** - FCM, which is Google's, needs a Firebase project, and is free.
2. **A connection the app itself holds open** - a foreground service with a persistent notification, or a
   distributor app that holds it on our behalf.

Everything below is a variation on those two. There is no third door: an app that is killed cannot poll.

## Option A - ntfy.sh public server, app subscribes directly

**How it would work.** The Worker POSTs to `ntfy.sh/<topic>`; the app holds a subscription and shows the
notification.

- **Cost and accounts:** none. No sign-up, no card. ([ntfy publishing docs](https://docs.ntfy.sh/publish/))
- **Capacity:** the public server limits a *visitor* to a daily message count. The commonly cited figure is
  **250 messages per day per IP**, with IPv6 counted per /64 subnet
  ([a 2026 write-up quoting the docs](https://deallocatedobjects.com/posts/self-hosted-ntfy-and-the-shared-ipv6-quota-behind-my-429s)).
  I could not get the docs' own limits table to render in a fetch, so treat 250 as "cited, not confirmed
  by me". Either way the shape is the problem: **every notification for every user leaves from the
  Worker's one IP**, so the whole app shares one daily allowance. At 250/day that is a few hundred gifts
  a day in total, and then 429s.
- **Security:** the topic is the password. Anyone who learns it can read that phone's notifications and
  post to it. ([ntfy docs](https://docs.ntfy.sh/publish/): "the topic is essentially a password"; reserving
  a name requires the paid Pro tier.) A 32-character random topic per device makes guessing infeasible;
  signing the payload and verifying it in the app closes the "someone guessed it" case.
- **Delivery when the app is closed:** this is the fatal part. Without the ntfy app installed, our app
  must keep its own connection alive - a foreground service with a permanent notification - and OPPO's
  battery manager is well known for killing exactly that. A notification that arrives only when the app is
  open is not a notification.

**Verdict:** works as a demonstration, fails as the product. The daily cap is shared by every user, and the
closed-app case depends on a foreground service his phone will kill.

## Option B - ntfy as a UnifiedPush distributor

**How it would work.** He installs the ntfy app, picks it as the distributor, and our app registers with it.

- **Cost and accounts:** none. ([ntfy phone docs](https://docs.ntfy.sh/subscribe/phone/#unifiedpush))
- **Delivery when the app is closed:** this is the one real advantage - the ntfy app holds the connection,
  so our app can be closed and still be woken.
- **The cost is a second app.** Two APKs to install, two things to keep running, and a setup step that has
  to be explained in one sentence or it will not happen. His phone is his own; he asked for one app.
- **Capacity:** unchanged. The messages still come from the Worker's IP, so the 250/day figure applies
  exactly as above.

**Verdict:** the best no-Google option, and still not enough, for the same capacity reason.

## Option C - self-hosted ntfy

- ntfy is a Go server with SQLite or PostgreSQL behind it
  ([config docs](https://docs.ntfy.sh/config/)). It cannot run on Cloudflare Workers, so it needs a host
  that stays up: a VPS, which is money, or a free tier somewhere that will sleep. It also becomes a second
  service to keep alive, which is the opposite of what he asked for when he said the server must not fall
  over.

**Verdict:** not free, and adds the exact fragility he complained about.

## Option D - Firebase Cloud Messaging

- **Cost:** free, no card, generous free tier.
- **Delivery:** the only option here that reliably reaches a closed app with no foreground service and no
  second app.
- **The blocker:** it needs a Firebase project. My standing instruction is not to create one, so this is a
  decision for him, not for me.

**Verdict:** the only option that actually closes the gap, and the only one that needs his yes.

## What I will build regardless of the answer

None of this depends on which channel wins, so it can be built now:

1. **A delivery port** - one interface the rest of the app talks to (`registerDevice`, `onMessage`), with
   an implementation that reports "no channel configured" honestly instead of pretending to have sent
   something. The current code already marks gifts and group reminders undeliverable; that is the right
   behaviour and it stays until a channel exists.
2. **Device registration** - the client half that hands a token or a topic to the Worker, and the Worker's
   table for it. Same shape either way.
3. **The notification kinds** already modelled - gift, group reminder, adhkar, prayer - wired to the port,
   so the day a channel exists they all start working at once.
4. **The payload signing** for the ntfy path, since it costs nothing and removes the topic-guessing risk
   from whichever option is chosen.

## The recommendation

Ask him the Firebase question in one line. It is his app, his phone, and his Google account; a project he
owns is the cleanest way to make a gift actually arrive. If he says no, the ntfy path gives a working
demonstration on one phone and the honest statement that it does not scale past a few hundred messages a
day.
