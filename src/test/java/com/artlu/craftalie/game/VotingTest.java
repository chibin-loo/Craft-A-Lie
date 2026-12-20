package com.artlu.craftalie.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VotingTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();
    private final UUID carol = UUID.randomUUID();
    private final UUID dave = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        Voting.clear();
        Voting.begin(List.of(alice, bob, carol, dave), false);
    }

    @Test
    void nobodyVotedMeansNoWinner() {
        assertTrue(Voting.mostVoted().isEmpty());
        assertTrue(Voting.tally().isEmpty());
    }

    @Test
    void clearWinner() {
        Voting.cast(alice, bob);
        Voting.cast(carol, bob);
        Voting.cast(dave, alice);
        assertEquals(List.of(bob), Voting.mostVoted());
        assertEquals(2, Voting.tally().get(bob));
        assertEquals(1, Voting.tally().get(alice));
    }

    @Test
    void tieReturnsEveryoneTied() {
        Voting.cast(alice, bob);
        Voting.cast(bob, alice);
        Voting.cast(carol, dave);
        assertEquals(Set.of(alice, bob, dave), Set.copyOf(Voting.mostVoted()));
    }

    @Test
    void changingAVoteReplacesTheOldOne() {
        Voting.cast(alice, bob);
        assertTrue(Voting.hasVoted(alice));
        Voting.cast(alice, carol);
        assertEquals(carol, Voting.voteOf(alice));
        assertEquals(1, Voting.tally().size());
        assertEquals(List.of(carol), Voting.mostVoted());
    }

    @Test
    void everyoneVotedOnlyCountsTheGivenVoters() {
        Voting.cast(alice, bob);
        Voting.cast(bob, alice);
        assertFalse(Voting.everyoneVoted(List.of(alice, bob, carol)));
        assertTrue(Voting.everyoneVoted(List.of(alice, bob)));
        // Nobody left to wait for
        assertTrue(Voting.everyoneVoted(List.of()));
    }

    @Test
    void revoteStartsFreshWithOnlyTheTiedPlayers() {
        Voting.cast(alice, bob);
        Voting.cast(bob, alice);
        Voting.begin(Voting.mostVoted(), true);
        assertTrue(Voting.isRevote());
        assertFalse(Voting.hasVoted(alice));
        assertTrue(Voting.isCandidate(alice));
        assertTrue(Voting.isCandidate(bob));
        assertFalse(Voting.isCandidate(carol));
    }

    @Test
    void clearForgetsEverything() {
        Voting.cast(alice, bob);
        Voting.begin(List.of(alice), true);
        Voting.clear();
        assertFalse(Voting.isRevote());
        assertTrue(Voting.candidates().isEmpty());
        assertNull(Voting.voteOf(alice));
    }
}
