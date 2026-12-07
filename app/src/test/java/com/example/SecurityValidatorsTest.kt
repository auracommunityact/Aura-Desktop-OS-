package com.example

import com.example.security.SecurityValidators
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityValidatorsTest {

    @Test
    fun validateHttpsApiUrl_acceptsHttpsAndRejectsHttpOrEmpty() {
        assertTrue(SecurityValidators.validateHttpsApiUrl("https://desktop.auracommunityact.org/").isSuccess)
        assertTrue(SecurityValidators.validateHttpsApiUrl("http://desktop.auracommunityact.org").isFailure)
        assertTrue(SecurityValidators.validateHttpsApiUrl("").isFailure)
        assertTrue(SecurityValidators.validateHttpsApiUrl("https://user:pass@desktop.example.com").isFailure)
    }

    @Test
    fun validateWssGatewayUrl_acceptsWssAndRejectsWs() {
        assertTrue(SecurityValidators.validateWssGatewayUrl("wss://gateway.auracommunityact.org/websockify").isSuccess)
        assertTrue(SecurityValidators.validateWssGatewayUrl("ws://gateway.auracommunityact.org/websockify").isFailure)
    }

    @Test
    fun validateRemoteFileNameAndPath_blocksTraversal() {
        assertTrue(SecurityValidators.validateRemoteFileName("project_notes.pdf").isSuccess)
        assertTrue(SecurityValidators.validateRemoteFileName("../etc/passwd").isFailure)
        assertTrue(SecurityValidators.validateRemoteFileName("bad/name.txt").isFailure)
        assertTrue(SecurityValidators.validateRemoteDirectoryPath("~").isSuccess)
        assertTrue(SecurityValidators.validateRemoteDirectoryPath("~/Documents").isSuccess)
        assertTrue(SecurityValidators.validateRemoteDirectoryPath("/etc/shadow").isFailure)
        assertTrue(SecurityValidators.validateRemoteDirectoryPath("~/../root").isFailure)
    }
}
