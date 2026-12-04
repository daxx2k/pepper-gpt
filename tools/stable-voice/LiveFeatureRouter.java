package com.softbankrobotics.pepper.pepperGPT;

/** Reuse the app's existing explicit feature recognizers, without new language regexes. */
final class LiveFeatureRouter {
    static boolean explicit(Object activity,String query) {
        for(String name:new String[]{"isStoryRequest","isRecipeRequest","isImageRequest","isTransformRequest"}){
            try{
                java.lang.reflect.Method method=activity.getClass().getDeclaredMethod(name,String.class);
                method.setAccessible(true);
                if(Boolean.TRUE.equals(method.invoke(activity,query)))return true;
            }catch(ReflectiveOperationException missing){}
        }
        return false;
    }
}
