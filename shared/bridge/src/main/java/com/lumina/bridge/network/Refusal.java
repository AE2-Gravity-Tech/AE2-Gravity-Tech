package com.lumina.bridge.network;

/** Why an order was not started. */
public enum Refusal {
    /** materials are missing, or have gone since it was planned */
    INCOMPLETE,
    /** more than the black hole can hold beside the jobs that run */
    TOO_BIG,
    /** too many orders already wait for what they lack */
    BUSY,
    /** the network has no hub that works */
    NO_HUB
}
