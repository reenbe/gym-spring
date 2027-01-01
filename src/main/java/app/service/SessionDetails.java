package app.service;

import app.domain.Member;
import app.domain.Session;

import java.util.List;

public record SessionDetails(Session session, List<Member> members) {
}
