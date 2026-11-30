package app.service;

import app.domain.Session;

public record TransferResult(Session from, Session to) {
}
