package com.softbankrobotics.pepper.pepperGPT;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Timestamp-based captions: overlapping speakers do not close each other's bubbles. */
final class LiveTimeline {
    static final class Segment {
        final int id;
        final String role;
        final long start;
        long end;
        final StringBuilder text = new StringBuilder();
        Segment(int id, String role, long start) { this.id=id; this.role=role; this.start=start; }
    }
    private final List<Segment> segments = new ArrayList<>();
    private final Set<String> seen = new java.util.LinkedHashSet<>();
    private int nextId;
    synchronized Segment append(String eventId, String role, String delta, long start, long end) {
        if (delta.isEmpty() || start<0 || end<start || (!eventId.isEmpty() && !seen.add(eventId))) return null;
        Segment last=null;
        for (int i=segments.size()-1;i>=0;i--) if (segments.get(i).role.equals(role)) { last=segments.get(i);break; }
        if (last==null || start-last.end>1800) {
            last=new Segment(nextId++,role,start);segments.add(last);
            if(segments.size()>128)segments.remove(0);
        }
        if (start<last.end && end<=last.end) return null; // stale/out-of-order replay
        if (last.text.length()+delta.length()>16000) return null;
        last.text.append(delta);last.end=end;
        if(seen.size()>4096)seen.remove(seen.iterator().next());
        return last;
    }
    synchronized String request(long offset) {
        Segment latest=null;
        for (Segment s:segments) if (s.role.equals("user") && s.start<=offset) latest=s;
        return latest==null ? "" : latest.text.toString().trim();
    }
    synchronized String latestUser() {
        for (int i=segments.size()-1;i>=0;i--) if (segments.get(i).role.equals("user")) return segments.get(i).text.toString().trim();
        return "";
    }
}
