package com.aprey.jira.plugin.openpoker;

public class PokerRequestException extends RuntimeException {
    private final int status;

    public PokerRequestException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
