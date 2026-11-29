# User specification

A user guide for P2P Chat.

## 1. What it is

P2P Chat lets you chat directly with one other person, computer to computer. There is no server,
no account and no sign-up. To talk, one of you hosts (your computer waits on a port) and the other
joins (connects to your address and port). That means you need either the other person's IP
address and port, or they need yours. Only two people share a chat at a time.

## 2. Install and setup

1. Install JDK 17 or newer (21 is recommended).
2. Open a terminal in the project folder.
3. Run this once to download the needed libraries:

   ```
   ./build.sh libs
   ```

On Windows, use `build.bat` in place of `./build.sh` for every command below.

## 3. Running the graphical client

```
./build.sh gui            (asks for your username on the first screen)
./build.sh gui alice      (pre-fills the username "alice")
```

On Linux/WSL this opens a native Windows window (it starts the Windows `java.exe`). On Windows,
run `build.bat gui [username]`. The optional username only pre-fills the login field; you can
still change it.

## 4. Running the console client

```
./build.sh console <username>
```

Quick start in two terminals on the same computer:

```
terminal 1:  ./build.sh console alice      then   /host 5001
terminal 2:  ./build.sh console bob        then   /connect 127.0.0.1 5001
```

Once connected, type any line that does not start with `/` to send it as a chat message.

## 5. GUI walkthrough

### Login screen

Enter a username and press Enter or the arrow button. Username rules: 1 to 10 letters or digits,
no spaces. If the name is not allowed, a short message tells you what is wrong.

### Chat scene

After login you reach the main screen:

- Contacts panel on the left: your saved contacts. Click a contact to join it, use the small x to
  delete it, and use "+ Add" to open a form (name, IP address or host name, port). The Quit button
  at the bottom closes the program (it ends any running chat politely first).
- Main area on the right, which shows one of three pages depending on what is happening:
  1. Host or Join. "Host a chat" waits for someone to join you; leave the port empty to let the
     system pick a free one. "Join a chat" connects to someone who is hosting; enter their address
     and port.
  2. Waiting page, shown while you wait for a peer or while a connection is being set up. It has a
     Cancel button to stop.
  3. Live chat, shown once you are connected. Type in the input bar at the bottom and press Enter
     to send. There is a Disconnect button to leave.

### Save as contact

A "Save as contact" button appears in the chat header only after you JOINED an address that is not
already in your contacts. When you are the host you cannot save the peer, because hosting does not
tell you the peer's address.

### Fullscreen and status

- `F11` toggles fullscreen; `Esc` leaves fullscreen.
- The status bar at the top shows the current state: "Not connected", "Waiting for a peer",
  "Connecting", or "Connected" with the peer's name and where the connection goes.

## 6. Console commands

Any line that does not start with `/` is sent as a chat message. Commands:

| Command | What it does |
|---|---|
| `/host [port]` | Wait for a peer on this port. Leave the port out and the system picks a free one. |
| `/connect <host> <port>` | Connect to a peer who is hosting. |
| `/call <contact>` | Connect to a saved contact by name. |
| `/disconnect` | Leave politely (the other side sees "the other side left"); also cancels a running wait. |
| `/state` | Show the current connection state. |
| `/contacts` | List your saved contacts. |
| `/add <name> <host> <port>` | Save a new contact. |
| `/del <name>` | Delete a saved contact. |
| `/history` | Show this session's messages with timestamps. |
| `/clear` | Clear the shown history. |
| `/help` | List the commands. |
| `/quit` | Close the client (ends any running chat first). |

## 7. Use cases

- Host a chat and have a friend join. You run `/host 5001` (console) or use "Host a chat" (GUI),
  tell your friend your address and the port, and they join you. You wait on the waiting page until
  they arrive.
- Join a friend who is hosting. Your friend hosts and sends you their address and port. You run
  `/connect <their address> <port>` (console) or use "Join a chat" (GUI). After the greeting
  exchange you are connected.
- Save and reuse a contact. In the console, `/add bob 192.168.0.5 5001` then later `/call bob`. In
  the GUI, after you join a new address a "Save as contact" button appears; save it, then click the
  contact to join next time.
- End a chat politely. Use `/disconnect` or the Disconnect button. The other side is told you left.
- What happens when the other side vanishes. If their program is killed or the network drops, the
  connection is reported as lost rather than a polite leave, because no goodbye was sent.

## 8. Things to know

- Contacts are saved automatically to `contacts_<username>.json` in the working directory, and
  loaded from there at start. If that file is corrupt, you are told and you start with an empty
  contact list; the next change overwrites the broken file.
- Chat messages are limited to 1000 characters.
- There are two ways a chat can end, reported differently:
  - "the other side left" (PEER_LEFT): the peer disconnected politely.
  - "connection lost" (CONNECTION_LOST): the peer vanished without a goodbye.
- Only two people share a chat. A second person cannot join an in-progress chat.
- Both computers must be able to reach each other on the network: on the same LAN, or with the
  host's port forwarded through its router or firewall. On the same machine use `127.0.0.1`.
- Diagnostic log lines (`HH:mm:ss [TAG] text`) go to stderr. In the console you can hide them with
  `2>/dev/null` or save them with `2>log.txt`, for example
  `./build.sh console alice 2>log.txt`.
