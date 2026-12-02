package com.h.browser.customtabs;

import android.net.Uri;
import android.os.Bundle;

import androidx.browser.customtabs.CustomTabsService;
import androidx.browser.customtabs.CustomTabsSessionToken;

import java.util.List;

public class HCustomTabsService extends CustomTabsService {

    @Override
    protected boolean warmup(long flags) {
        return true;
    }

    @Override
    protected boolean newSession(CustomTabsSessionToken sessionToken) {
        return true;
    }

    @Override
    protected boolean mayLaunchUrl(CustomTabsSessionToken sessionToken, Uri url,
                                   Bundle extras, List<Bundle> otherLikelyBundles) {
        return true;
    }

    @Override
    protected boolean updateVisuals(CustomTabsSessionToken sessionToken, Bundle bundle) {
        return true;
    }

    @Override
    protected Bundle extraCommand(String commandName, Bundle args) {
        return null;
    }

    @Override
    protected boolean requestPostMessageChannel(CustomTabsSessionToken sessionToken,
                                                Uri postMessageOrigin) {
        return false;
    }

    @Override
    protected int postMessage(CustomTabsSessionToken sessionToken, String message, Bundle extras) {
        return RESULT_FAILURE_DISALLOWED;
    }

    @Override
    protected boolean validateRelationship(CustomTabsSessionToken sessionToken, int relation,
                                          Uri origin, Bundle extras) {
        return false;
    }

    @Override
    protected boolean receiveFile(CustomTabsSessionToken sessionToken, Uri uri, int purpose,
                                  Bundle extras) {
        return false;
    }
}
