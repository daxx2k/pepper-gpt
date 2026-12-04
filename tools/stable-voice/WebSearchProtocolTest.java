package com.softbankrobotics.pepper.pepperGPT;

import org.json.*;

public final class WebSearchProtocolTest {
    private static JSONObject fixture(boolean searched,String url)throws Exception{
        JSONArray output=new JSONArray();
        if(searched)output.put(new JSONObject().put("type","web_search_call").put("status","completed"));
        JSONObject citation=new JSONObject().put("type","url_citation").put("url",url).put("title","Official announcement");
        output.put(new JSONObject().put("type","message").put("content",new JSONArray().put(new JSONObject()
            .put("type","output_text").put("text","An update was announced. \uE200cite\uE202source1\uE201")
            .put("annotations",new JSONArray().put(citation).put(citation)))));
        return new JSONObject().put("status","completed").put("output",output);
    }
    private static void rejected(JSONObject response)throws Exception{
        boolean rejected=false;try{WebSearchProtocol.parse(response);}catch(IllegalStateException e){rejected=true;}
        assert rejected : "Never claim a sourced lookup without completed search and citations";
    }
    public static void main(String[] args)throws Exception{
        assert LiveBackendTools.forRequest(true,true).length()==2 : "Camera capability must not suppress web capability";
        assert LiveBackendTools.forRequest(true,false).length()==1;
        assert LiveBackendTools.forRequest(false,true).getJSONObject(0).getJSONObject("function").getString("name").equals(WebSearchProtocol.TOOL);
        assert LiveBackendTools.forRequest(false,false).length()==0;
        JSONObject request=WebSearchProtocol.body("gpt-5.6-luna","Latest robotics news",false,"2026-12-04");
        assert request.getString("model").equals("gpt-5.6-luna");
        assert !request.getBoolean("store");assert !request.has("previous_response_id");assert !request.has("messages");
        assert request.getJSONArray("tools").getJSONObject(0).getString("type").equals("web_search");
        assert request.getString("tool_choice").equals("required");assert request.getInt("max_tool_calls")==1;
        assert WebSearchProtocol.body("custom-model","Notizie",true,"2026-12-04").getString("instructions").contains("Italian");
        assert !WebSearchProtocol.body("custom-model","News",false,"2026-12-04").has("reasoning");
        WebSearchProtocol.Result result=WebSearchProtocol.parse(fixture(true,"https://example.org/news"));
        assert result.sources.length()==1 : "Deduplicate citations";
        assert result.reply.equals("An update was announced.") : "Keep citation markup out of speech";
        rejected(fixture(false,"https://example.org/news"));
        rejected(fixture(true,"javascript:alert(1)"));
        rejected(fixture(true,"https://example.org/news").put("status","incomplete"));
        assert !WebSearchProtocol.publicUrl("file:///private/file");
        assert !WebSearchProtocol.publicUrl("https://name:secret@example.org");
        if(args.length==2 && args[0].equals("--export")){
            java.nio.file.Files.write(java.nio.file.Paths.get(args[1]),new JSONObject().put("function",WebSearchProtocol.function()).put("tools",LiveBackendTools.forRequest(true,true)).put("request",request).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }else if(args.length==1){
            JSONObject actual=new JSONObject(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[0])),java.nio.charset.StandardCharsets.UTF_8));
            WebSearchProtocol.Result parsed=WebSearchProtocol.parse(actual);System.out.println("Actual API result parsed; citations="+parsed.sources.length());
        }
        System.out.println("Search contract, real-source validation, speech cleanup and link-policy tests passed.");
    }
}
