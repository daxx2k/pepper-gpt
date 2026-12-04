package com.softbankrobotics.pepper.pepperGPT;

public final class LiveRegressionTest {
    static final class App {
        private boolean isStoryRequest(String text){return LanguageRules.route(text).startsWith("tell me a story");}
        private boolean isRecipeRequest(String text){return "recipe".equals(text);}
        private boolean isImageRequest(String text){return false;}
        private boolean isTransformRequest(String text){return false;}
    }
    public static void main(String[] args) throws Exception {
        org.json.JSONArray seeded=LiveProtocol.history(new org.json.JSONArray("[{\"role\":\"user\",\"content\":\"Hello\"},{\"role\":\"assistant\",\"content\":\"Hi\"}]"));
        assert seeded.length()==2;
        assert seeded.getJSONObject(0).getJSONArray("content").getJSONObject(0).getString("type").equals("input_text");
        assert seeded.getJSONObject(1).getJSONArray("content").getJSONObject(0).getString("type").equals("output_text");
        assert LiveFeatureRouter.explicit(new App(),"Mi puoi dire una storia corta?");
        assert LiveFeatureRouter.explicit(new App(),"Could you tell me a short story?");
        assert LiveFeatureRouter.explicit(new App(),"recipe");
        assert !LiveFeatureRouter.explicit(new App(),"What is two plus two?");
        LiveIdlePolicy idle=new LiveIdlePolicy(300000,1000);
        assert idle.remaining(300999)==1;
        assert idle.remaining(301000)==0;
        idle.human(100000);assert idle.remaining(350000)==50000;
        assert new LiveIdlePolicy(0,1).remaining(Long.MAX_VALUE)==Long.MAX_VALUE;
        LiveTimeline t=new LiveTimeline();
        LiveTimeline.Segment user=t.append("u1","user","What is",100,400);
        LiveTimeline.Segment ack=t.append("a1","assistant","Mm-hmm.",450,700);
        LiveTimeline.Segment continuation=t.append("u2","user"," two plus two?",800,1200);
        assert user.id==continuation.id : "An acknowledgment must not split the user's phrase";
        assert user.text.toString().equals("What is two plus two?") : "Keep transcript whitespace";
        assert ack.role.equals("assistant");
        assert t.append("u2","user"," two plus two?",800,1200)==null : "Duplicate events";
        assert t.append("late","user"," old fragment",50,100)==null : "Stale replay";
        LiveTimeline.Segment next=t.append("u3","user","Tell me a story",4000,5100);
        assert next.id!=user.id : "New user bubble";
        assert t.request(1300).equals("What is two plus two?") : "Delegate the utterance at its timestamp";
        assert t.request(6000).equals("Tell me a story");
        assert t.append("bad","user","bad",9,8)==null;
        assert ConversationCue.greeting("Hello Pepper!");
        assert ConversationCue.greeting("Buongiorno Pepper");
        assert ConversationCue.select("Congratulations!","I passed an exam","congratulations",true,false).equals("nice_reaction_02");
        assert ConversationCue.select("I can't predict that.","What will happen?","uncertain",true,false).equals("uncertain");
        assert LanguageRules.route("Mi puoi dire una storia corta?").startsWith("tell me a story");
        assert LanguageRules.route("Could you tell me a short story?").startsWith("tell me a story");
        PcmQueue queue=new PcmQueue();assert queue.offer(new byte[480]);assert queue.poll().length==480;
        assert !queue.offer(new byte[9*1024*1024]);queue.clear();assert queue.poll()==null;
        System.out.println("Live transcript, contextual gesture, language route and audio-bound regression checks passed.");
    }
}
