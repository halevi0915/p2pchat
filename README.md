# P2P chat (backend, phases 0-4)

Java / Swing peer-to-peer chat over TCP. This snapshot contains the complete **backend** (model,
storage, protocol, network) and a console client. The Swing GUI (phases 5-7) is still to do.

## Setup (Linux / WSL)

1. JDK 17 or newer (tested with 21), `curl`.
2. `./build.sh libs` downloads Gson and JUnit into `lib/`.

## Commands

| What | Command |
|---|---|
| compile | `./build.sh` |
| run all tests | `./build.sh test` |
| console client | `./build.sh console alice` |

## Console client

A full text client: every backend feature can be used from the terminal. Try it in two terminals:

```
terminal 1:  ./build.sh console alice      then   /host 5001
terminal 2:  ./build.sh console bob        then   /connect 127.0.0.1 5001
```
Text that does not start with `/` is sent as a chat message.

| Command | |
|---|---|
| `/host <port>` | wait for a peer |
| `/connect <host> <port>` | connect to a peer |
| `/call <contact>` | connect to a saved contact |
| `/disconnect` | graceful goodbye (the other side shows "left"); cancels a running wait |
| `/state` | current connection state |
| `/contacts`, `/add <name> <host> <port>`, `/del <name>` | contact list, saved automatically to `contacts_<user>.json` in the working directory |
| `/history`, `/clear` | messages of this session with time stamps |
| `/help`, `/quit` | |

Closing a terminal abruptly (Ctrl+C) = the other side shows "connection lost".
Log lines (`[TAG] ...`) go to stderr: hide them with `2>/dev/null`, save them with `2>log.txt`.

## Layout

```
src/p2pchat/
  Config.java, Log.java          constants (Roomy's conf.py) and a tiny logger
  model/       Message, Contact, ContactList, ChatHistory, Username
  storage/     ContactStorage (Gson), StorageException
  protocol/    ProtocolMessage, MessageType, Protocol (encode/parse), ProtocolException
  network/     ConnectionManager (+ ConnectionListener, ConnectionState, DisconnectReason,
               ConnectionException, LineReader)
  console/     ConsoleMain  - full console client (all features, no GUI)
test/p2pchat/  JUnit 5 tests mirroring src (157 tests, real sockets on localhost)
docs/          dev-notes-hu.md - draft of the developer spec for phases 1-4 (Hungarian)
```

## Wire protocol

One JSON object per line (UTF-8, `\n`-terminated), with a `type` field:

```
{"type":"hello","username":"alice","timestamp":1732180000000}
{"type":"chat","username":"alice","content":"hi!","timestamp":1732180005000}
{"type":"bye","timestamp":1732180100000}
```
Both sides send `hello` right after the TCP connection is up and wait for the other's `hello`.
Lines that are not valid messages are dropped; the connection stays up.

## What the GUI phases will use

`ConnectionManager` is the only class the GUI needs on the network side:
`startHosting(port)`, `connect(host, port, timeoutMs)`, `sendChat(text)`, `disconnect()`, `getState()`.
Everything else comes back through a `ConnectionListener` **on background threads** - wrap the
callbacks in `SwingUtilities.invokeLater`. Contacts: `ContactStorage.load/save`, file name from
`ContactStorage.fileNameFor(username)`.
