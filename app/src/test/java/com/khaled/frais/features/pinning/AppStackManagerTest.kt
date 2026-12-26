package com.khaled.frais.features.pinning

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStackManagerTest {

    @Test
    fun createStack_allowsTwoDifferentApps() {
        assertTrue(
            AppStackManager.canCreateStack(
                listOf("com.example.one", "com.example.two"),
                emptyList()
            )
        )
    }

    @Test
    fun createStack_rejectsDuplicateApps() {
        assertFalse(
            AppStackManager.canCreateStack(
                listOf("com.example.one", "com.example.one"),
                emptyList()
            )
        )
    }

    @Test
    fun createStack_rejectsAppAlreadyInAnotherStack() {
        assertFalse(
            AppStackManager.canCreateStack(
                listOf("com.example.one", "com.example.two"),
                listOf(listOf("com.example.one", "com.example.three"))
            )
        )
    }

    @Test
    fun createStack_ignoresPackageNameCase() {
        assertFalse(
            AppStackManager.canCreateStack(
                listOf("COM.EXAMPLE.ONE", "com.example.two"),
                listOf(listOf("com.example.one", "com.example.three"))
            )
        )
    }

    @Test
    fun createStackFromApp_rejectsAppsFromAnotherStack() {
        assertFalse(
            AppStackManager.canCreateStackFromSource(
                listOf("com.example.one", "com.example.two"),
                "com.example.one",
                listOf("com.example.one", "com.example.three"),
                listOf(listOf("com.example.two", "com.example.four"))
            )
        )
    }

    @Test
    fun createStackFromApp_allowsAppsFromSourceStack() {
        assertTrue(
            AppStackManager.canCreateStackFromSource(
                listOf("com.example.one", "com.example.two"),
                "com.example.one",
                listOf("com.example.one", "com.example.two"),
                emptyList()
            )
        )
    }

    @Test
    fun removeAppFromStack_doesNotRemoveMissingPackage() {
        assertTrue(
            AppStackManager.removePackageFromStack(
                listOf("com.example.one", "com.example.two"),
                "com.example.missing"
            ) == null
        )
    }

    @Test
    fun removeAppFromStack_matchesIgnoringCase() {
        assertTrue(
            AppStackManager.removePackageFromStack(
                listOf("com.example.one", "com.example.two"),
                "COM.EXAMPLE.ONE"
            ) == listOf("com.example.two")
        )
    }

    @Test
    fun moveAppToStack_rejectsPackageMissingFromSource() {
        assertFalse(
            AppStackManager.canMovePackage(
                listOf("com.example.one", "com.example.two"),
                listOf("com.example.three", "com.example.four"),
                emptyList(),
                "com.example.missing"
            )
        )
    }

    @Test
    fun moveAppToStack_rejectsTargetDuplicateIgnoringCase() {
        assertFalse(
            AppStackManager.canMovePackage(
                listOf("com.example.one", "com.example.two"),
                listOf("COM.EXAMPLE.ONE", "com.example.four"),
                emptyList(),
                "com.example.one"
            )
        )
    }

    @Test
    fun packageKey_ignoresCase() {
        assertTrue(
            AppStackManager.packageKey("COM.EXAMPLE.ONE") ==
                AppStackManager.packageKey("com.example.one")
        )
    }

    @Test
    fun moveAppToStack_allowsValidMove() {
        assertTrue(
            AppStackManager.canMovePackage(
                listOf("com.example.one", "com.example.two"),
                listOf("com.example.three", "com.example.four"),
                emptyList(),
                "com.example.one"
            )
        )
    }

    @Test
    fun moveAppToStack_rejectsPackageAlreadyInAnotherStack() {
        assertFalse(
            AppStackManager.canMovePackage(
                listOf("com.example.one", "com.example.two"),
                listOf("com.example.three", "com.example.four"),
                listOf(listOf("com.example.one", "com.example.five")),
                "com.example.one"
            )
        )
    }

    @Test
    fun moveAppToStack_rejectsSourcePackageWithDifferentCaseInOtherStack() {
        assertFalse(
            AppStackManager.canMovePackage(
                listOf("com.example.one", "com.example.two"),
                listOf("com.example.three", "com.example.four"),
                listOf(listOf("COM.EXAMPLE.ONE", "com.example.five")),
                "com.example.one"
            )
        )
    }
}
