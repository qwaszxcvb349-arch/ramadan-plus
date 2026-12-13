#!/usr/bin/env bash
# The capture fixture: one fixed demo account, invented people, invented content.
#
# Why this file exists. The live page is public, and a frame of a chat list carries whatever the
# account it was taken on carries: a name, an email, a phone number. A real account's frames cannot
# be published at all, and blurring them takes the layout with them - which is how the page ended up
# showing a grey block where the chat screens should be. So the device run signs in to an account
# this file creates, with people and content this file invents. The frames then need no blurring to
# be publishable, and the page shows the real layout.
#
# What it makes, all of it through the deployed API, none of it real:
#   - one fixed account (demo@ramadan.plus) with a fixed display name and no phone number;
#   - four contacts with invented Arabic names, each of them an account with a fixed address;
#   - a friendship and a direct conversation with each of them, with messages in both directions;
#   - one group with a neutral name, with the contacts in it and a message from one of them;
#   - one image message, from the app's own sticker assets;
#   - one voice-note message, from an audio file that ships in the repo;
#   - one status from a contact, and one from the demo account;
#   - one call-log row: a call the demo account started and ended.
#
# It is idempotent on purpose. Every run signs in to the same account and finds what the last run
# made, because a fixture that made a new group and four new contacts every run would fill the
# account with duplicates until the chat list stopped showing the layout it is there to show.
#
# Sourced by scripts/emulator-checks.sh after API_BASE is set. Nothing here fails the run: a seed
# step that could not complete is recorded in evidence-fixture.txt and the capture carries on with
# whatever is there, because a missing fixture is a smaller loss than a run with no frames.

DEMO_EMAIL="demo@ramadan.plus"
# The demo account's own password. It guards nothing real: the account holds only invented content,
# and the same value has to work on every run or the capture cannot sign in.
DEMO_PASS="DemoCapture-2026-fixture"
DEMO_NAME="حساب التجربة"
DEMO_DEVICE="capture-fixture-demo"

DEMO_GROUP_NAME="مجموعة التجربة"
DEMO_GROUP_DESCRIPTION="مجموعة للعرض بس، كل اللي فيها متخترع"

# name|address - invented people. The word «تجربة» is in every name so nobody mistakes one of them
# for a person, and none of the addresses belong to anyone.
DEMO_CONTACTS=(
  "نور تجربة|nour.demo@ramadan.plus"
  "سامي تجربة|sami.demo@ramadan.plus"
  "هدى تجربة|huda.demo@ramadan.plus"
  "كريم تجربة|karim.demo@ramadan.plus"
)

# The captures this fixture is responsible for. Each one is declared synthetic in the manifest the
# page reads, which is what lets it publish them unblurred instead of dropping them.
DEMO_CAPTURES=(
  "screenshot-chats-signed-in.png"
  "screenshot-chats-dark.png"
  "screenshot-chat-thread-signed-in.png"
  "screenshot-chat-thread-dark.png"
  "screenshot-chat-appearance-sheet.png"
  "screenshot-chat-attachment-sheet.png"
  "screenshot-group-info.png"
  "screenshot-group-members.png"
  "screenshot-status-viewer.png"
  "screenshot-status-list.png"
  "screenshot-calls.png"
  "screenshot-call-details.png"
  "screenshot-new-call.png"
  "screenshot-contact-info.png"
  "screenshot-invite-members.png"
  "screenshot-invite-qr.png"
)

fixture_api() { curl -s -m 30 "$@"; }

# One request, with the rate limit handled the way a client has to handle it: wait the number of
# seconds the server names and try again. Six accounts created in one burst is exactly the pattern
# that trips the auth bucket, and a seed that gave up on the first 429 would leave the chat list
# empty on every run.
fixture_request() {
  local attempt=0 wait body
  while [ "$attempt" -lt 4 ]; do
    body=$(fixture_api "$@")
    if ! printf '%s' "$body" | grep -q '"code":"rate_limited"'; then
      printf '%s' "$body"
      return 0
    fi
    wait=$(printf '%s' "$body" | jq -r '.error.retry_after_seconds // 15' 2>/dev/null)
    [ -n "$wait" ] && [ "$wait" -gt 0 ] 2>/dev/null || wait=15
    # A bucket that asks for minutes is a bucket this run has already spent. Waiting it out would
    # eat the device slot for a fixture that is only there to make the pictures look real, so the
    # call gives up and says so instead.
    if [ "$wait" -gt 90 ]; then
      echo "rate limited for ${wait}s: giving up on this call rather than holding the device" >&2
      printf '%s' "$body"
      return 0
    fi
    echo "rate limited, waiting ${wait}s" >&2
    sleep "$wait"
    attempt=$((attempt + 1))
  done
  printf '%s' "$body"
}

# Register the account, or sign in to it when the last run already made it. Prints the access token.
fixture_login() {
  local email="$1" device="$2" name="$3" body token
  body=$(fixture_request -X POST "$API_BASE/auth/email/register" \
    -H 'Content-Type: application/json' \
    -d "{\"device_id\":\"$device\",\"email\":\"$email\",\"password\":\"$DEMO_PASS\",\"display_name\":\"$name\"}")
  token=$(printf '%s' "$body" | jq -r '.tokens.access_token // empty' 2>/dev/null)
  if [ -z "$token" ]; then
    body=$(fixture_request -X POST "$API_BASE/auth/email/login" \
      -H 'Content-Type: application/json' \
      -d "{\"device_id\":\"$device\",\"email\":\"$email\",\"password\":\"$DEMO_PASS\"}")
    token=$(printf '%s' "$body" | jq -r '.tokens.access_token // empty' 2>/dev/null)
  fi
  printf '%s' "$token"
}

fixture_user_id() {
  fixture_api "$API_BASE/me" -H "Authorization: Bearer $1" | jq -r '.user.id // .id // empty' 2>/dev/null
}

# A friendship, both ways: the request from one side, the accept from the other. Already friends is
# the normal second run, and the server says so with a conflict - which is not a failure here.
fixture_be_friends() {
  local from_token="$1" from_user="$2" to_user="$3" to_token="$4" request_id accept pending conv
  local request_raw
  request_raw=$(fixture_request -X POST "$API_BASE/friends/requests" \
    -H "Authorization: Bearer $from_token" -H 'Content-Type: application/json' \
    -d "{\"user_id\":\"$to_user\"}")
  request_id=$(printf '%s' "$request_raw" | jq -r '.id // empty' 2>/dev/null)
  if [ -n "$request_id" ]; then
    # The accept is the addressee's, so it carries the addressee's token: a request id is not a
    # permission to accept on someone else's behalf. Its answer carries the direct conversation the
    # server made, which is the conversation the thread screen opens.
    accept=$(fixture_request -X POST "$API_BASE/friends/requests/$request_id/accept" \
      -H "Authorization: Bearer $to_token")
    conv=$(printf '%s' "$accept" | jq -r '.conversation_id // empty' 2>/dev/null)
    echo "friends accept: $(printf '%s' "$accept" | head -c 240)" >&2
    [ -n "$conv" ] && { printf '%s' "$conv"; return 0; }
  else
    echo "friends request returned no id: $(printf '%s' "$request_raw" | head -c 240)" >&2
  fi
  # No new request: either they are already friends, or an earlier run left one pending. A pending
  # request lives in the addressee's inbox, so it is accepted from there.
  # The inbox is read leniently and without filtering by sender: these are fixture accounts, the only
  # requests they ever receive are the fixture's own, and the 13 December run proved that a filter on
  # `from_user_id` finds nothing while a request sits there pending - the field is not in the answer
  # the way the model reads it. Accepting any pending request is what makes the second run work.
  pending=$(fixture_request "$API_BASE/friends/requests?direction=incoming" \
    -H "Authorization: Bearer $to_token" \
    | jq -r '((.items // .requests // .data // [])[] | objects | select((.status // "pending") == "pending") | .id) // empty' 2>/dev/null | head -1)
  if [ -n "$pending" ]; then
    accept=$(fixture_request -X POST "$API_BASE/friends/requests/$pending/accept" \
      -H "Authorization: Bearer $to_token")
    conv=$(printf '%s' "$accept" | jq -r '.conversation_id // empty' 2>/dev/null)
    [ -n "$conv" ] && { printf '%s' "$conv"; return 0; }
  fi
  printf ''
}

fixture_direct_conversation() {
  local token="$1" peer="$2"
  fixture_api -X POST "$API_BASE/conversations/direct" \
    -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -d "{\"user_id\":\"$peer\"}" | jq -r '.id // empty' 2>/dev/null
}

# A text message. The client id is derived from the words, so a second run is the same message and
# the server drops the duplicate instead of the list growing by one every run.
fixture_text() {
  local token="$1" conversation="$2" client="$3" body="$4"
  fixture_api -o /dev/null -X POST "$API_BASE/conversations/$conversation/messages" \
    -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -d "$(jq -nc --arg c "$client" --arg b "$body" '{client_id:$c,type:"text",body:$b}')" >/dev/null 2>&1 || true
}

fixture_media_upload() {
  local token="$1" kind="$2" path="$3" mime="$4"
  fixture_api -X POST "$API_BASE/media" \
    -H "Authorization: Bearer $token" \
    -F "kind=$kind" -F "file=@$path;type=$mime" | jq -r '.id // .media_id // empty' 2>/dev/null
}

fixture_media_message() {
  local token="$1" conversation="$2" client="$3" type="$4" media="$5" extra="$6"
  fixture_api -o /dev/null -X POST "$API_BASE/conversations/$conversation/messages" \
    -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -d "$(jq -nc --arg c "$client" --arg t "$type" --arg m "$media" --argjson x "${extra:-{\}}" \
      '{client_id:$c,type:$t,media_id:$m} + $x')" >/dev/null 2>&1 || true
}

# The group, reused by name when it already exists. A group created once per run would push the
# chat list into scrolling within a few runs, and a scrolling list is not the layout to photograph.
fixture_group() {
  local token="$1" existing
  existing=$(fixture_api "$API_BASE/groups" -H "Authorization: Bearer $token" \
    | jq -r --arg n "$DEMO_GROUP_NAME" '(.items // .groups // [])[] | select(.name==$n) | .id' 2>/dev/null \
    | head -1)
  if [ -n "$existing" ]; then
    printf '%s' "$existing"
    return 0
  fi
  fixture_api -X POST "$API_BASE/groups" \
    -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -d "$(jq -nc --arg n "$DEMO_GROUP_NAME" --arg d "$DEMO_GROUP_DESCRIPTION" \
      '{name:$n,description:$d,visibility:"private"}')" | jq -r '.id // empty' 2>/dev/null
}

# Everyone in the group: each contact joins with the group's own code. Joining twice is a conflict,
# which is the second run's normal answer and not a failure.
fixture_group_join() {
  local token="$1" code="$2"
  [ -n "$code" ] || return 0
  fixture_api -o /dev/null -X POST "$API_BASE/groups/join" \
    -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -d "$(jq -nc --arg c "$code" '{join_code:$c}')" >/dev/null 2>&1 || true
}

# One call row in the log: the demo account rings a contact and ends the call. There is no route
# that writes a call row directly - a row is what a call leaves behind - so the fixture makes a call.
fixture_call_row() {
  local token="$1" conversation="$2" call_id
  call_id=$(fixture_api -X POST "$API_BASE/calls" \
    -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -d "$(jq -nc --arg c "$conversation" '{conversation_id:$c,kind:"audio"}')" \
    | jq -r '.id // .call.id // empty' 2>/dev/null)
  [ -n "$call_id" ] || return 0
  fixture_api -o /dev/null -X POST "$API_BASE/calls/$call_id/end" \
    -H "Authorization: Bearer $token" >/dev/null 2>&1 || true
}

# The declaration the live page reads from the artifact. `all` is not used: the run's other frames
# are real screens of the app and need no declaration, and a blanket "everything is invented" would
# be a claim that is not true.
fixture_write_manifest() {
  local files='{}' name
  for name in "${DEMO_CAPTURES[@]}"; do
    files=$(printf '%s' "$files" | jq --arg n "$name" \
      '. + {($n): {synthetic: true, account: "demo@ramadan.plus"}}')
  done
  jq -n --argjson files "$files" --arg email "$DEMO_EMAIL" --arg name "$DEMO_NAME" \
    --arg group "$DEMO_GROUP_NAME" '{
      note: "اللقطات اللي على حساب العرض: الحساب والجهات والرسائل والمجموعة والحالة والمكالمة كلها متخترعة بالكامل عن طريق سكربت الفحص (scripts/capture-fixture.sh)، ومفيش فيها بريد أو رقم أو اسم حقيقي.",
      account: {email: $email, display_name: $name, phone: null, group: $group},
      files: $files
    }' > capture-manifest.json
}

# Everything, in one call. Sets DEMO_TOKEN / DEMO_USER_ID / FRIEND_TOKEN / FRIEND_USER_ID /
# FRIEND_EMAIL / FRIEND_NAME / FRIEND_CONVERSATION for the capture steps that follow.
capture_fixture_seed() {
  local first="${DEMO_CONTACTS[0]}" entry name email token user conversation group_id group_code
  FRIEND_NAME="${first%%|*}"
  FRIEND_EMAIL="${first##*|}"
  SELF_NAME="$DEMO_NAME"
  SESSION_EMAIL="$DEMO_EMAIL"
  SESSION_PASS="$DEMO_PASS"

  {
    echo "--- the capture fixture on $API_BASE ---"
    DEMO_TOKEN=$(fixture_login "$DEMO_EMAIL" "$DEMO_DEVICE" "$DEMO_NAME")
    DEMO_USER_ID=$(fixture_user_id "$DEMO_TOKEN")
    echo "demo_account=$([ -n "$DEMO_TOKEN" ] && echo yes || echo no) demo_user=$([ -n "$DEMO_USER_ID" ] && echo yes || echo no)"

    if [ -z "$DEMO_TOKEN" ]; then
      echo "the demo account could not be created or signed in to; the chat captures will be missing"
      return 0
    fi

    FRIEND_TOKEN=$(fixture_login "$FRIEND_EMAIL" "capture-fixture-b" "$FRIEND_NAME")
    FRIEND_USER_ID=$(fixture_user_id "$FRIEND_TOKEN")
    echo "first_contact=$FRIEND_NAME signed_in=$([ -n "$FRIEND_TOKEN" ] && echo yes || echo no)"

    if [ -n "$FRIEND_TOKEN" ] && [ -n "$FRIEND_USER_ID" ]; then
      FRIEND_CONVERSATION=$(fixture_be_friends "$DEMO_TOKEN" "$DEMO_USER_ID" "$FRIEND_USER_ID" "$FRIEND_TOKEN")
      [ -n "$FRIEND_CONVERSATION" ] || FRIEND_CONVERSATION=$(fixture_direct_conversation "$DEMO_TOKEN" "$FRIEND_USER_ID")
      echo "conversation=$([ -n "$FRIEND_CONVERSATION" ] && echo yes || echo no)"
      if [ -n "$FRIEND_CONVERSATION" ]; then
        fixture_text "$FRIEND_TOKEN" "$FRIEND_CONVERSATION" "fixture-nour-1" "السلام عليكم، جرب الرسائل"
        fixture_text "$DEMO_TOKEN" "$FRIEND_CONVERSATION" "fixture-demo-1" "وعليكم السلام، وصلت"
        fixture_text "$FRIEND_TOKEN" "$FRIEND_CONVERSATION" "fixture-nour-2" "تمام، هبعتلك صورة"
      fi
    fi

    # The other three contacts, so the list draws more than one row and the group has people in it.
    local member_tokens=() member_ids=()
    for entry in "${DEMO_CONTACTS[@]:1}"; do
      name="${entry%%|*}"
      email="${entry##*|}"
      sleep 2
      token=$(fixture_login "$email" "capture-fixture-${email%%@*}" "$name")
      user=$(fixture_user_id "$token")
      [ -n "$token" ] && [ -n "$user" ] || continue
      conversation=$(fixture_be_friends "$DEMO_TOKEN" "$DEMO_USER_ID" "$user" "$token")
      [ -n "$conversation" ] || conversation=$(fixture_direct_conversation "$DEMO_TOKEN" "$user")
      if [ -n "$conversation" ]; then
        fixture_text "$token" "$conversation" "fixture-${email%%@*}-1" "أهلاً، دي رسالة من حساب العرض"
      fi
      member_tokens+=("$token")
      member_ids+=("$user")
      echo "contact=$name signed_in=yes"
    done

    group_id=$(fixture_group "$DEMO_TOKEN")
    echo "group=$([ -n "$group_id" ] && echo yes || echo no)"
    if [ -n "$group_id" ]; then
      group_code=$(fixture_api "$API_BASE/groups/$group_id" -H "Authorization: Bearer $DEMO_TOKEN" \
        | jq -r '.join_code // empty' 2>/dev/null)
      local i=0
      while [ "$i" -lt "${#member_tokens[@]}" ]; do
        fixture_group_join "${member_tokens[$i]}" "$group_code"
        i=$((i + 1))
      done
      local group_conversation
      group_conversation=$(fixture_api -X POST "$API_BASE/conversations/group" \
        -H "Authorization: Bearer $DEMO_TOKEN" -H 'Content-Type: application/json' \
        -d "$(jq -nc --arg g "$group_id" '{group_id:$g}')" | jq -r '.id // empty' 2>/dev/null)
      echo "group_conversation=$([ -n "$group_conversation" ] && echo yes || echo no)"
      if [ -n "$group_conversation" ] && [ "${#member_tokens[@]}" -gt 0 ]; then
        fixture_text "${member_tokens[0]}" "$group_conversation" "fixture-group-1" \
          "رمضان كريم عليكم كلكم"
        fixture_text "$DEMO_TOKEN" "$group_conversation" "fixture-group-2" "علينا وعليكم، جاهزين للختمة"
      fi
    fi

    # One image and one voice note, from files that ship in this repo. The image is a sticker
    # asset and the voice note is the shortest audio file here - both invented content, both real
    # files, so the bubbles are drawn from what a person would actually send.
    if [ -n "${FRIEND_CONVERSATION:-}" ]; then
      local image_id voice_id
      image_id=$(fixture_media_upload "$DEMO_TOKEN" image "app/src/main/assets/stickers/fanoos.png" "image/png")
      echo "image_upload=$([ -n "$image_id" ] && echo yes || echo no)"
      [ -n "$image_id" ] && fixture_media_message "$DEMO_TOKEN" "$FRIEND_CONVERSATION" \
        "fixture-image-1" "image" "$image_id" ""
      voice_id=$(fixture_media_upload "$DEMO_TOKEN" voice "app/src/main/res/raw/adhan_cc0_beautiful.ogg" "audio/ogg")
      echo "voice_upload=$([ -n "$voice_id" ] && echo yes || echo no)"
      [ -n "$voice_id" ] && fixture_media_message "$DEMO_TOKEN" "$FRIEND_CONVERSATION" \
        "fixture-voice-1" "voice" "$voice_id" '{"duration_ms":4200}'
    fi

    # A status from a contact and one from the demo account: the status row and the viewer both
    # need something to draw, and a status that says it is a test status is the honest content.
    if [ -n "${FRIEND_TOKEN:-}" ]; then
      fixture_api -o /dev/null -X POST "$API_BASE/statuses" \
        -H "Authorization: Bearer $FRIEND_TOKEN" -H 'Content-Type: application/json' \
        -d '{"kind":"text","body":"حالة تجربة على حساب العرض"}' >/dev/null 2>&1 || true
    fi
    fixture_api -o /dev/null -X POST "$API_BASE/statuses" \
      -H "Authorization: Bearer $DEMO_TOKEN" -H 'Content-Type: application/json' \
      -d '{"kind":"text","body":"حالة تجربة على حساب العرض"}' >/dev/null 2>&1 || true

    if [ -n "${FRIEND_CONVERSATION:-}" ]; then
      fixture_call_row "$DEMO_TOKEN" "$FRIEND_CONVERSATION"
      echo "call_row=attempted"
    fi

    fixture_write_manifest
    echo "manifest=$(jq -r '.files | length' capture-manifest.json 2>/dev/null || echo 0) captures declared synthetic"
  } > evidence-fixture.txt 2>&1 || true
  cat evidence-fixture.txt || true
}
