# P2P Chat

A Java Swing peer-to-peer chat over TCP, with no central server. Two people connect their
computers directly: one side hosts (listens on a port), the other joins (connects to that
port). There are two front-ends sharing one backend: a Swing graphical client and a text
console client.

## Requirements

- JDK 17 or newer (tested with 21).
- `curl` (used by `./build.sh libs` to download the dependencies).

## Setup (Linux / WSL)

Run this once to download Gson 2.11.0 and the JUnit console launcher into `lib/`:

```
./build.sh libs
```

Windows users run the same subcommands with `build.bat` instead of `./build.sh`.

## Commands

| What | Command |
|---|---|
| compile | `./build.sh` |
| run all tests | `./build.sh test` |
| console client | `./build.sh console <user>` |
| graphical client | `./build.sh gui [user]` |

On Linux/WSL, `./build.sh gui [user]` launches the native Windows `java.exe` so the window is a
real Windows window. On Windows, use `build.bat gui [user]`. The optional `user` argument only
pre-fills the login field.

## Quick start (console, two terminals)

```
terminal 1:  ./build.sh console alice      then   /host 5001
terminal 2:  ./build.sh console bob        then   /connect 127.0.0.1 5001
```

Any line that does not start with `/` is sent as a chat message. Type `/help` for the full list
of commands.

## Source layout

```
src/p2pchat/
  Config.java, Log.java          shared constants and a tiny stderr logger
  model/       Message, Contact, ContactList, ChatHistory, Username
  storage/     ContactStorage (Gson), StorageException
  protocol/    ProtocolMessage, MessageType, Protocol (encode/parse), ProtocolException
  network/     ConnectionManager (+ ConnectionListener, ConnectionState, DisconnectReason,
               ConnectionException, LineReader)
  console/     ConsoleMain  - full text client, every feature, no GUI
  gui/         AppFrame, LoginPanel, ChatScene and the Swing widgets
test/p2pchat/  JUnit 5 tests mirroring src (real sockets on localhost)
docs/          dev-notes-hu.md - an early Hungarian draft of the developer notes
```

## Wire protocol (in short)

One JSON object per line (UTF-8, `\n` terminated), each with a `type` field:

```
{"type":"hello","username":"alice","timestamp":1732180000000}
{"type":"chat","username":"alice","content":"hi!","timestamp":1732180005000}
{"type":"bye","timestamp":1732180100000}
```

Both sides send `hello` as soon as the TCP connection is up and wait for the other's `hello`.
Lines that are not valid messages are dropped and the connection stays up.

## More documentation

- [developer specification.md](developer%20specification.md): architecture, components, UML and
  sequence diagrams, the connection state machine, threading model and the full wire protocol.
- [user specification.md](user%20specification.md): a user guide with install and run steps,
  a GUI walkthrough, the console command reference and common use cases.

## License

There is no license file in this repository.
