# P2P chat (backend, phases 0-4)

Java / Swing peer-to-peer chat over TCP. This snapshot contains the complete **backend** (model,
storage, protocol, network) and a console test harness. The Swing GUI (phases 5-7) is still to do.

## Setup

1. JDK 17 or newer (tested with 21).
2. Download the two libraries into `lib/`:
   - Windows PowerShell: `.\build.ps1 libs`
   - macOS / Linux / Git Bash: `./build.sh libs`

## Commands

| What | Windows PowerShell | macOS / Linux / Git Bash |
|---|---|---|
| compile | `.\build.ps1` | `./build.sh` |
| run all tests | `.\build.ps1 test` | `./build.sh test` |
| console chat | `.\build.ps1 console alice` | `./build.sh console alice` |

(If PowerShell blocks the script: `powershell -ExecutionPolicy Bypass -File .\build.ps1 test`.)

## Try it: two terminals

```
terminal 1:  console alice      then   /host 5001
terminal 2:  console bob        then   /connect 127.0.0.1 5001
```
Type text to chat. `/disconnect` = graceful goodbye, the other side shows "the other side left".
Close one terminal abruptly (Ctrl+C) = the other side shows "connection lost". `/help` lists the rest.

## Layout

```
src/p2pchat/
  Config.java, Log.java          constants (Roomy's conf.py) and a tiny logger
  model/       Message, Contact, ContactList, ChatHistory, Username
  storage/     ContactStorage (Gson), StorageException
  protocol/    ProtocolMessage, MessageType, Protocol (encode/parse), ProtocolException
  network/     ConnectionManager (+ ConnectionListener, ConnectionState, DisconnectReason,
               ConnectionException, LineReader)
  console/     ConsoleMain  - throwaway test harness, no GUI
test/p2pchat/  JUnit 5 tests mirroring src (140 tests, real sockets on localhost)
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
