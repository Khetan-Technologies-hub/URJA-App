package com.khetantechnologies.urja.auth

import android.app.Activity

object GoogleSignInActivityHolder {
    @Volatile
    var activity: Activity? = null
}