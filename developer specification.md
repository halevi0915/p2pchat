# Developer specification

P2P Chat is a serverless peer-to-peer chat. Exactly two peers talk over a single TCP connection.
One side hosts (opens a listening socket and waits), the other joins (connects to that socket).
Once the TCP connection is up, both sides perform a symmetric `hello` handshake, after which they
exchange chat messages until one side leaves. There is no server, no account and no relay.

## 1. Overview and goals

- Two peers, one TCP connection, no central component.
- One backend, two front-ends: a Swing GUI (`p2pchat.gui`) and a console client
  (`p2pchat.console`). Both drive the same network and storage code.
- The network layer is fully decoupled from the user interface. It knows nothing about Swing and
  reports everything asynchronously through a listener interface.
- Business and validation logic that does not need a display is kept in plain classes so it can be
  unit tested without a GUI.

## 2. Build and run

The build is a hand-rolled script, not Maven or Gradle.

- `./build.sh libs` downloads Gson 2.11.0 and the JUnit console launcher into `lib/`.
- `./build.sh` (or `./build.sh compile`) compiles `src` and `test` into `out/`.
- `./build.sh test` compiles and runs the JUnit 5 suite.
- `./build.sh console <user>` runs the console client.
- `./build.sh gui [user]` runs the GUI. On Linux/WSL it launches the native Windows `java.exe`
  so the window is a real Windows window; on Windows use `build.bat gui [user]`.

Dependencies: Gson is needed at runtime (JSON for the protocol and the contacts file); the JUnit
console launcher is needed only for the tests.

## 3. Architecture

Layered design. Each layer depends only on the layers below it. The two front-ends sit on top of
a shared backend.

```
front-ends:   console (ConsoleMain)        gui (AppFrame -> LoginPanel, ChatScene, widgets)
                        \                   /
network:                 ConnectionManager (+ ConnectionListener, ConnectionState,
                         DisconnectReason, LineReader, ConnectionException)
protocol:                Protocol, ProtocolMessage, MessageType, ProtocolException
model:                   Message, Contact, ContactList, ChatHistory, Username
storage:                 ContactStorage, StorageException
shared:                  Config (constants), Log (stderr logger)
```

### Package `p2pchat`

- `Config`: all tunable constants in one place. `USERNAME_MAX_LEN = 10`, `MAX_TEXT_LENGTH = 1000`,
  `MAX_LINE_LENGTH = 8192`, `CONNECT_TIMEOUT_MS = 5000`, `HANDSHAKE_TIMEOUT_MS = 5000`,
  `CLOSE_GRACE_MS = 500`, and the contacts file prefix and suffix.
- `Log`: a tiny logger that writes timestamped `[TAG] text` lines to stderr so they never mix with
  the chat output on stdout. Logging can be turned off with `Log.setEnabled(false)`.

### Package `model` (pure data, no I/O)

- `Message`: one chat message. Immutable, holds `sender`, `text` and a `timestamp` in epoch
  milliseconds.
- `Contact`: a saved peer with `name`, `host` and `port`. The field names match the JSON keys in
  the contacts file. The fields are not final because Gson fills them by reflection and bypasses
  the constructor, so `isValid()` exists for the storage layer to check every loaded entry
  (non-blank name and host, port between 1 and 65535).
- `ContactList`: an ordered list of contacts with unique names compared case-insensitively
  (`"Alice"` equals `"alice"`). All operations are synchronized.
- `ChatHistory`: the messages of the current conversation, oldest first. All operations are
  synchronized.
- `Username`: validation only. A name is 1 to `Config.USERNAME_MAX_LEN` letters or digits, no
  spaces. `Username.RULES` is the human-readable rule string reused across the UI.

### Package `storage`

- `ContactStorage`: loads and saves a `ContactList` as a Gson JSON array of
  `{"name","host","port"}` objects. `fileNameFor(username)` builds `contacts_<username>.json`,
  replacing any character other than letters, digits, `-` and `_` with `_` for safety. A missing
  file loads as an empty list. A corrupt file (not valid JSON, not an array, empty, an invalid
  entry, or a duplicate name) throws `StorageException`; the caller shows the message and starts
  empty. The next successful save overwrites the broken file.
- `StorageException`: checked exception carrying a user-facing message.

### Package `protocol`

- `ProtocolMessage`: one message on the wire. A single flat Gson class with `type`, `username`,
  `content` and `timestamp`. Factory methods `hello(username)`, `chat(username, content, ts)` and
  `bye()`. Fields are not final because Gson fills them by reflection.
- `MessageType`: the enum `HELLO`, `CHAT`, `BYE`. Each maps to its lower-case JSON value through
  `@SerializedName` (`hello`, `chat`, `bye`).
- `Protocol`: `encode(message)` turns a `ProtocolMessage` into a single compact JSON line (HTML
  escaping disabled, newlines inside text escaped as `\n` so one message is always one line).
  `parse(line)` turns a received line back into a `ProtocolMessage`. Parsing rejects a blank line,
  invalid JSON, a non-object root, and an unknown or missing `type`. Unknown extra fields are
  ignored. Required fields depend on the type: `hello` needs `username`; `chat` needs `username`
  and `content`; `bye` needs nothing more.
- `ProtocolException`: thrown by `parse` for a malformed line.

### Package `network`

- `ConnectionManager`: the sole network entry point. Owns the single connection, both modes (host
  and join), the handshake, chat sending and the goodbye. It knows nothing about Swing; everything
  it reports goes through a `ConnectionListener`. See sections 4, 6 and 7.
- `ConnectionListener`: callback interface (`onStateChanged`, `onPeerConnected`,
  `onMessageReceived`, `onDisconnected`, `onError`). All callbacks run on background threads, never
  on the Swing thread.
- `ConnectionState`: `DISCONNECTED`, `LISTENING`, `CONNECTING`, `CONNECTED`.
- `DisconnectReason`: `LOCAL_CLOSE`, `PEER_LEFT`, `CONNECTION_LOST`.
- `LineReader`: reads `\n` terminated lines one character at a time with a hard length limit of
  `Config.MAX_LINE_LENGTH` (8192) characters. A line longer than the limit is skipped and reported
  as `LineTooLongException` so a misbehaving peer cannot make the client allocate unbounded memory.
- `LineTooLongException`, `ConnectionException`: the network exceptions. `ConnectionException` is
  the checked error thrown by the synchronous public actions.

### Package `console`

- `ConsoleMain`: a full text client built directly on `ConnectionManager`, a `ContactList` and a
  `ChatHistory`. It reads commands from stdin, prints chat and events to stdout, and loads/saves
  contacts from `contacts_<username>.json` in the working directory. Its inner `PrintingListener`
  implements `ConnectionListener` and prints every event; this runs on background threads, which is
  fine for a `PrintStream`.

### Package `gui`

- `GuiMain`: entry point. Installs the theme and shows `AppFrame`. An optional first argument
  pre-fills the login username.
- `AppFrame`: the single window. A `CardLayout` holds a login card and a chat card; it shows the
  login page first and switches to the `ChatScene` after a valid username is entered. `F11` toggles
  fullscreen and `Esc` leaves it. Closing the window or the Quit button calls `shutdown()` on the
  scene to end any running connection politely before exit.
- `LoginPanel`: the first screen, one username field validated by `InputChecks.usernameError`.
- `ChatScene`: the glue between the widgets and the backend. It owns a `ConnectionManager` wrapped
  with `ConnectionManager.swingListener(...)`, a `ContactBook` and a `ChatHistory`. Its main area
  is a `CardLayout` with three pages keyed to the connection state: an offline page (host or join),
  a waiting page, and the live chat page. Because the backend does not report where the connection
  goes, the scene remembers what the user did (hosting vs joined, host, port) to build the status
  text and to decide when the "Save as contact" button is useful.
- Non-Swing testable logic:
  - `InputChecks`: validates usernames, hosts, ports and contact names, returning user-facing
    messages. No Swing, so unit tested without a display.
  - `Texts`: builds every sentence the GUI shows from backend values (state titles, status detail,
    disconnect notices, time formatting). No Swing.
  - `ContactBook`: the contacts plus the file they live in. Every change is saved at once and
    rolled back in memory if the save fails, so the list on screen always matches what was
    reported. No Swing.
- Thin widgets (grouped here, not drawn individually in the class diagram): `ConnectPanel`,
  `WaitingPanel`, `ChatView`, `InputBar`, `StatusBar`, `ContactsPanel`, and the shared look-and-feel
  helpers `Theme`, `FlatButton`, `RoundedPanel`, `HintTextField`, `Spinner`, `Notifier`.

## 4. ConnectionManager public API

| Method | Returns | Behavior |
|---|---|---|
| `startHosting(int port)` | `int` | Host mode. Binds the port before returning (so "port in use" is reported at once as a `ConnectionException`), moves to `LISTENING`, and starts the accept thread. `port` 0 lets the system pick a free port. Returns the bound port. |
| `connect(String host, int port, int timeoutMs)` | `void` | Join mode. Validates the arguments, moves to `CONNECTING` and returns immediately. The outcome arrives through the listener (`onStateChanged(CONNECTED)` and `onPeerConnected`, or `onError`). |
| `sendChat(String text)` | `Message` | Sends a chat line. Rejects empty text and text longer than `Config.MAX_TEXT_LENGTH` (1000). Returns the `Message` as sent so the caller can add it to its own history. Throws if not `CONNECTED` or the write fails. |
| `disconnect()` | `void` | Ends whatever is going on: stops waiting (`LISTENING`), aborts a connection attempt (`CONNECTING`), or says goodbye and closes (`CONNECTED`). Does nothing when already `DISCONNECTED`. |
| `getState()` | `ConnectionState` | The current state. |
| `getUsername()` | `String` | The local username. |

The constructor takes `(String username, ConnectionListener listener)`. An invalid username throws
`IllegalArgumentException`.

### Swing helpers

Listener callbacks run on background threads, so a Swing caller must hop to the Event Dispatch
Thread. `ConnectionManager` provides this out of the box:

- `ConnectionManager.SwingListener`: a `ConnectionListener` built from five `Consumer` callbacks,
  each wrapped in `SwingUtilities.invokeLater`.
- `ConnectionManager.swingListener(...)`: a static factory that returns such a listener from lambdas.
  The GUI (`ChatScene`) uses this, which is why its callbacks can touch Swing components directly.

## 5. Class diagram

```mermaid
classDiagram
    class ConnectionManager {
        +startHosting(int port) int
        +connect(String host, int port, int timeoutMs) void
        +sendChat(String text) Message
        +disconnect() void
        +getState() ConnectionState
        +getUsername() String
    }
    class ConnectionListener {
        <<interface>>
        +onStateChanged(ConnectionState)
        +onPeerConnected(String)
        +onMessageReceived(Message)
        +onDisconnected(DisconnectReason)
        +onError(String)
    }
    class ConnectionState {
        <<enumeration>>
        DISCONNECTED
        LISTENING
        CONNECTING
        CONNECTED
    }
    class DisconnectReason {
        <<enumeration>>
        LOCAL_CLOSE
        PEER_LEFT
        CONNECTION_LOST
    }
    class MessageType {
        <<enumeration>>
        HELLO
        CHAT
        BYE
    }
    class Protocol {
        +encode(ProtocolMessage) String
        +parse(String) ProtocolMessage
    }
    class ProtocolMessage
    class LineReader
    class Message
    class Contact
    class ContactList
    class ChatHistory
    class ContactStorage
    class ConsoleMain
    class ChatScene
    class ContactBook
    class AppFrame
    class LoginPanel

    ConnectionManager --> ConnectionListener : reports to
    ConnectionManager ..> ConnectionState : uses
    ConnectionManager ..> DisconnectReason : uses
    ConnectionManager ..> Protocol : uses
    ConnectionManager ..> ProtocolMessage : uses
    ConnectionManager ..> LineReader : uses
    ConnectionManager ..> Message : creates
    Protocol ..> ProtocolMessage : builds
    ProtocolMessage --> MessageType : has
    ChatHistory o-- Message : holds
    ContactList o-- Contact : holds
    ContactStorage ..> ContactList : loads/saves
    ConsoleMain --> ConnectionManager : owns
    ConsoleMain ..|> ConnectionListener : supplies
    ChatScene --> ConnectionManager : owns
    ChatScene ..> ConnectionListener : supplies via swingListener
    ChatScene --> ContactBook : uses
    ContactBook --> ContactStorage : uses
    AppFrame --> LoginPanel : shows
    AppFrame --> ChatScene : shows
```

The 22 GUI widgets are not all drawn. Only `AppFrame`, `LoginPanel` and `ChatScene` appear; the
thin widgets and look-and-feel helpers are described in prose in section 3.

## 6. Wire protocol

One JSON object per line, UTF-8, `\n` terminated. `Protocol.encode` produces compact single-line
JSON; newlines inside chat text are escaped as `\n`, so one message is always exactly one line.
`LineReader` splits the incoming stream on `\n`.

Example lines (as produced by the code):

```
{"type":"hello","username":"alice","timestamp":1732180000000}
{"type":"chat","username":"alice","content":"hi!","timestamp":1732180005000}
{"type":"bye","timestamp":1732180100000}
```

Fields and rules:

- `type` (required): `hello`, `chat` or `bye`. A missing or unknown type is rejected.
- `username`: required for `hello` and `chat`.
- `content`: required for `chat`; carries the chat text (at most `Config.MAX_TEXT_LENGTH` = 1000
  characters, enforced by `sendChat`).
- `timestamp`: epoch milliseconds, set by the sender.
- Unknown extra fields are ignored.
- Any line longer than `Config.MAX_LINE_LENGTH` = 8192 characters is dropped.
- A line that is not a valid message (bad JSON, missing required field, unexpected `hello` after
  the handshake) is dropped and the connection stays up; only end of stream or `bye` ends it.

## 7. Threading model

- The caller's thread (the GUI's Event Dispatch Thread, or the console's main loop) calls the
  synchronous actions `startHosting`, `connect`, `sendChat` and `disconnect`.
- Host mode starts an accept thread that blocks in `accept()`. When a peer arrives it becomes the
  reader thread for that session.
- Join mode starts a connect thread that opens the socket, then becomes the reader thread.
- One lock guards the mutable state (`state`, `serverSocket`, `session`). A per-session `writeLock`
  serializes writes, because both the caller thread (`sendChat`) and the reader thread (handshake,
  goodbye) can write.
- Every way a session can end (user, `bye`, read error, write error, failed handshake) funnels
  through `endSession`, which runs at most once per session. That guarantees `onDisconnected` fires
  exactly once for an established connection.
- Listener callbacks are always made outside the lock, so a callback may safely call back into the
  manager (for example `disconnect()` from inside `onDisconnected`). A listener that throws is
  caught and logged so it cannot kill a worker thread.
- `disconnect()` on an established connection sends `bye`, shuts down the output, then waits up to
  `Config.CLOSE_GRACE_MS` for the peer to close so the peer sees `PEER_LEFT` rather than
  `CONNECTION_LOST`.

## 8. Connection lifecycle

```mermaid
stateDiagram-v2
    [*] --> DISCONNECTED
    DISCONNECTED --> LISTENING : startHosting(port)
    DISCONNECTED --> CONNECTING : connect(host, port)
    LISTENING --> CONNECTING : peer accepted
    LISTENING --> DISCONNECTED : disconnect() (cancel wait)
    CONNECTING --> CONNECTED : hello handshake ok
    CONNECTING --> DISCONNECTED : handshake or connect failed / cancelled
    CONNECTED --> DISCONNECTED : disconnect() / bye received / connection lost
    DISCONNECTED --> [*]
```

## 9. Connect, chat and disconnect flow

Host is peer A, joiner is peer B. Each has its own `ConnectionManager`.

```mermaid
sequenceDiagram
    participant A as Host A (ConnectionManager)
    participant B as Joiner B (ConnectionManager)
    Note over A: startHosting(port) -> LISTENING
    B->>A: TCP connect (connect -> CONNECTING)
    Note over A: peer accepted -> CONNECTING
    A->>B: hello (username A)
    B->>A: hello (username B)
    Note over A,B: handshake ok -> CONNECTED, onPeerConnected on both
    A->>B: chat ("hi")
    Note over B: onMessageReceived
    B->>A: chat ("hey")
    Note over A: onMessageReceived
    A->>B: bye (disconnect on A)
    Note over A: onDisconnected(LOCAL_CLOSE)
    Note over B: onDisconnected(PEER_LEFT)
```

If a peer vanishes instead of leaving politely, the other side reads end of stream and reports a
lost connection:

```mermaid
sequenceDiagram
    participant A as Peer A (ConnectionManager)
    participant B as Peer B (ConnectionManager)
    Note over A,B: CONNECTED
    Note over B: process killed / cable pulled
    B--xA: TCP closes (no bye)
    Note over A: readLine returns null (EOF)
    Note over A: onDisconnected(CONNECTION_LOST)
```

## 10. Error handling and DisconnectReason

- `LOCAL_CLOSE`: the local user ended the connection (`disconnect`, Quit, window closed). Forced
  even if a `bye` was also exchanged, because the local close is what the user did.
- `PEER_LEFT`: the peer sent a `bye` before closing.
- `CONNECTION_LOST`: the stream ended or an I/O error occurred without a `bye` (peer crashed,
  network dropped, write failed).
- Failures before a connection is established (connect refused, handshake timeout, accept failure)
  are reported through `onError`, not `onDisconnected`. A connection attempt that the user cancels
  is treated as expected and reported as neither an error nor a disconnect.

## 11. Testing

JUnit 5 tests live under `test/p2pchat`, mirroring the `src` package layout. Run them with
`./build.sh test`. The network tests exercise `ConnectionManager` over real localhost sockets
(host and join, handshake, chat, both polite and abrupt disconnects, cancellation). The non-Swing
GUI logic (`InputChecks`, `Texts`, `ContactBook`) is unit tested without a display, which is why
that logic lives outside the Swing widgets.
