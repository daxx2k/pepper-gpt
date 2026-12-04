package com.softbankrobotics.pepper.pepperGPT;
import org.json.*;

/** The Live startup history schema differs from Chat Completions. */
final class LiveProtocol {
    static JSONArray history(JSONArray raw) {
        JSONArray result=new JSONArray();int budget=8000;
        java.util.List<JSONObject> selected=new java.util.ArrayList<>();
        for(int i=raw.length()-1;i>=0 && selected.size()<8 && budget>0;i--){
            JSONObject row=raw.optJSONObject(i);if(row==null)continue;
            String role=row.optString("role"),text=row.optString("content");
            if((!role.equals("user")&&!role.equals("assistant"))||text.isEmpty())continue;
            if(text.length()>Math.min(2500,budget))text=text.substring(0,Math.min(2500,budget));
            budget-=text.length();
            try{
                selected.add(new JSONObject().put("type","message").put("role",role).put("content",new JSONArray()
                    .put(new JSONObject().put("type",role.equals("assistant")?"output_text":"input_text").put("text",text))));
            }catch(JSONException invalid){throw new IllegalArgumentException(invalid);}
        }
        for(int i=selected.size()-1;i>=0;i--)result.put(selected.get(i));return result;
    }
}
