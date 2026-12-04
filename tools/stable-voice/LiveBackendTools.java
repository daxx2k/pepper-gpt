package com.softbankrobotics.pepper.pepperGPT;

import org.json.*;

/** Capability availability is independent: camera permission must not hide web search. */
final class LiveBackendTools {
    static JSONArray forRequest(boolean cameraAllowed,boolean webEnabled)throws JSONException{
        JSONArray tools=new JSONArray();
        if(cameraAllowed)tools.put(new JSONObject().put("type","function").put("function",new JSONObject()
            .put("name","capture_pepper_view").put("description","Take one current head-camera photo for this user's scene question.")
            .put("parameters",new JSONObject().put("type","object").put("properties",new JSONObject()).put("additionalProperties",false))));
        if(webEnabled)tools.put(WebSearchProtocol.function());
        return tools;
    }
}
