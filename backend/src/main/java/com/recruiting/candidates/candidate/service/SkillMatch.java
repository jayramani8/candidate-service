package com.recruiting.candidates.candidate.service;

/** How a multi-skill filter is applied. */
public enum SkillMatch {
    /** Candidate must have every requested skill. */
    ALL,
    /** Candidate must have at least one requested skill. */
    ANY
}
