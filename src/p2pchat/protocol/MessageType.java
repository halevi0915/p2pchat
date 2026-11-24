package p2pchat.protocol;

import com.google.gson.annotations.SerializedName;

/** The message types of the wire protocol. The JSON value is the lower-case name. */
public enum MessageType {
    /** First message of both sides: tells the peer our user name. */
    @SerializedName("hello") HELLO,
    /** A chat text. */
    @SerializedName("chat") CHAT,
    /** Orderly goodbye, sent right before closing the connection. */
    @SerializedName("bye") BYE
}
