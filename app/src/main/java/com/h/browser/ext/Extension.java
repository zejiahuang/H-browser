package com.h.browser.ext;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class Extension {

    public String id;
    public String name;
    public String version = "";
    public String description = "";
    public String popup = "";
    public String options = "";
    public String dir;
    public JSONObject manifest;
    public boolean enabled;
    public final List<ContentScript> contentScripts = new ArrayList<>();

    public static final class ContentScript {
        public final List<String> matches = new ArrayList<>();
        public final List<String> excludes = new ArrayList<>();
        public final List<String> js = new ArrayList<>();
        public final List<String> css = new ArrayList<>();
        public String runAt = "document-start";
    }
}
