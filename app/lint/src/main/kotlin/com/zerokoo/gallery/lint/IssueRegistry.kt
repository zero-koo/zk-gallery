package com.zerokoo.gallery.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API

class ZkLintRegistry : IssueRegistry() {
    override val api = CURRENT_API
    override val minApi = 10
    override val vendor =
        Vendor(
            vendorName = "zerokoo",
            identifier = "com.zerokoo.gallery.lint",
        )
    override val issues =
        listOf(
            BannedNetworkApisDetector.ISSUE,
        )
}
