package com.lumina.twinstar.algorithm.execution;

import com.lumina.twinstar.algorithm.model.Mem;
import com.lumina.twinstar.algorithm.model.Pattern;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Index each active task once. A window gets just one timing sample per
 * insertion, even when several jobs use the same pattern. */
final class ReturnIndex {
    private static final class Producers {
        final Map<Integer, List<Task>> byItem = new HashMap<>();
        final Map<Integer, Task> byPattern = new HashMap<>();
    }

    private final Map<Job, Producers> jobs = new IdentityHashMap<>();
    private Map<Integer, Map<Integer, Integer>> counts = new HashMap<>();

    void add(Job job) {
        Producers p = new Producers();
        jobs.put(job, p);
        for (Task task : job.tasks) {
            p.byPattern.put(task.pattern, task);
            Pattern pat = job.snap.pattern(task.pattern);
            for (int i = 0; i < pat.outputCount(); i++) {
                int item = pat.outputItem(i);
                List<Task> list = p.byItem.computeIfAbsent(item, k -> new ArrayList<>(1));
                if (!list.isEmpty() && list.get(list.size() - 1) == task)
                    continue;
                list.add(task);
                counts.computeIfAbsent(item, k -> new HashMap<>()).merge(task.pattern, 1, Integer::sum);
            }
        }
    }

    /** Consume the index built for one detached job. Only shared counts need merging. */
    void install(Job job, ReturnIndex prepared) {
        if (jobs.isEmpty()) {
            counts = prepared.counts;
        } else {
            prepared.counts.forEach((item, incoming) -> {
                Map<Integer, Integer> active = counts.putIfAbsent(item, incoming);
                if (active != null)
                    incoming.forEach((pattern, n) -> active.merge(pattern, n, Integer::sum));
            });
        }
        jobs.put(job, prepared.jobs.values().iterator().next());
    }

    Set<Integer> patterns(int item) {
        Map<Integer, Integer> patterns = counts.get(item);
        return patterns == null ? Set.of() : patterns.keySet();
    }

    List<Task> tasks(Job job, int item) {
        return jobs.get(job).byItem.getOrDefault(item, List.of());
    }

    Task task(Job job, int pattern) {
        return jobs.get(job).byPattern.get(pattern);
    }

    void remove(Job job) {
        Producers p = jobs.remove(job);
        if (p == null)
            return;
        if (jobs.isEmpty()) {
            counts = new HashMap<>();
            return;
        }
        p.byItem.forEach((item, tasks) -> {
            Map<Integer, Integer> patterns = counts.get(item);
            for (Task task : tasks)
                patterns.computeIfPresent(task.pattern, (id, n) -> n == 1 ? null : n - 1);
            if (patterns.isEmpty())
                counts.remove(item);
        });
    }

    boolean removeFinished(Job job) {
        if (job.finished)
            remove(job);
        return job.finished;
    }

    void clear() {
        jobs.clear();
        counts.clear();
    }

    long memoryBytes() {
        long bytes = Mem.hashMap(jobs.size()) + Mem.hashMap(counts.size());
        for (Producers p : jobs.values()) {
            bytes += Mem.hashMap(p.byPattern.size()) + Mem.hashMap(p.byItem.size());
            for (List<Task> tasks : p.byItem.values())
                bytes += Mem.arrayList(tasks.size());
        }
        for (Map<Integer, Integer> patterns : counts.values())
            bytes += Mem.hashMapOfInts(patterns);
        return bytes;
    }
}
