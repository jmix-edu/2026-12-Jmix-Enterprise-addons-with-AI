package com.company.wagonrepair.rail;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Граф железнодорожных путей в памяти: узлы с координатами, неориентированные рёбра с весом
 * (километры со штрафом подъездных путей) и длиной в километрах. Файл собирает утилита
 * tools/rail-graph/build_rail_graph.py, формат описан в её шапке.
 * Кратчайший путь - алгоритм Дейкстры на двоичной куче.
 */
public class RailGraph {

    static final int MAGIC = 0x57524731;
    /** Дальше этого от главного пути станция к графу не привязывается. */
    static final double SNAP_LIMIT_KM = 5.0;
    private static final double CELL = 0.05;

    private final float[] lon;
    private final float[] lat;
    private final String header;
    // смежность в формате CSR: соседи узла v - adj[start[v] .. start[v+1])
    private final int[] start;
    private final int[] adj;
    private final float[] adjWeight;
    private final float[] adjLength;
    // сетка по главным узлам для привязки точки
    private final Map<Long, int[]> grid = new HashMap<>();

    public RailGraph(float[] lon, float[] lat, boolean[] main,
                     int[] a, int[] b, float[] weight, float[] length) {
        this(lon, lat, main, a, b, weight, length, "");
    }

    private RailGraph(float[] lon, float[] lat, boolean[] main,
                      int[] a, int[] b, float[] weight, float[] length, String header) {
        this.lon = lon;
        this.lat = lat;
        this.header = header;
        int n = lon.length;
        start = new int[n + 1];
        for (int i = 0; i < a.length; i++) {
            start[a[i] + 1]++;
            start[b[i] + 1]++;
        }
        for (int v = 0; v < n; v++) {
            start[v + 1] += start[v];
        }
        adj = new int[a.length * 2];
        adjWeight = new float[a.length * 2];
        adjLength = new float[a.length * 2];
        int[] fill = Arrays.copyOf(start, n);
        for (int i = 0; i < a.length; i++) {
            put(fill, a[i], b[i], weight[i], length[i]);
            put(fill, b[i], a[i], weight[i], length[i]);
        }
        Map<Long, int[]> cells = new HashMap<>();
        Map<Long, Integer> sizes = new HashMap<>();
        for (int v = 0; v < n; v++) {
            if (main[v]) {
                sizes.merge(cell(lon[v], lat[v]), 1, Integer::sum);
            }
        }
        sizes.forEach((k, s) -> cells.put(k, new int[s]));
        Map<Long, Integer> used = new HashMap<>();
        for (int v = 0; v < n; v++) {
            if (main[v]) {
                long k = cell(lon[v], lat[v]);
                int i = used.merge(k, 1, Integer::sum) - 1;
                cells.get(k)[i] = v;
            }
        }
        grid.putAll(cells);
    }

    private void put(int[] fill, int from, int to, float weight, float length) {
        int i = fill[from]++;
        adj[i] = to;
        adjWeight[i] = weight;
        adjLength[i] = length;
    }

    /**
     * Читает граф из gzip-файла утилиты.
     */
    public static RailGraph read(InputStream gz) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(gz, 1 << 16))) {
            if (in.readInt() != MAGIC) {
                throw new IOException("Не файл графа путей");
            }
            String header = in.readUTF();
            int n = in.readInt();
            float[] lon = new float[n];
            float[] lat = new float[n];
            for (int v = 0; v < n; v++) {
                lon[v] = in.readFloat();
                lat[v] = in.readFloat();
            }
            boolean[] main = new boolean[n];
            for (int v = 0; v < n; v++) {
                main[v] = in.readByte() != 0;
            }
            int m = in.readInt();
            int[] a = new int[m];
            int[] b = new int[m];
            float[] weight = new float[m];
            float[] length = new float[m];
            for (int i = 0; i < m; i++) {
                a[i] = in.readInt();
                b[i] = in.readInt();
                weight[i] = in.readFloat();
                length[i] = in.readFloat();
            }
            return new RailGraph(lon, lat, main, a, b, weight, length, header);
        }
    }

    public String getHeader() {
        return header;
    }

    public int size() {
        return lon.length;
    }

    public double lon(int v) {
        return lon[v];
    }

    public double lat(int v) {
        return lat[v];
    }

    /**
     * Ближайший узел главного пути не дальше {@link #SNAP_LIMIT_KM}, иначе -1.
     */
    public int snap(double pointLon, double pointLat) {
        int best = -1;
        double bestKm = SNAP_LIMIT_KM;
        // 5 км - меньше одной ячейки 0,05 градуса по широте, хватает соседних ячеек ±2 по долготе на севере
        long cx = (long) Math.floor(pointLon / CELL);
        long cy = (long) Math.floor(pointLat / CELL);
        for (long dx = -2; dx <= 2; dx++) {
            for (long dy = -2; dy <= 2; dy++) {
                int[] nodes = grid.get(key(cx + dx, cy + dy));
                if (nodes == null) {
                    continue;
                }
                for (int v : nodes) {
                    double d = RailRoute.straightKm(pointLon, pointLat, lon[v], lat[v]);
                    if (d <= bestKm) {
                        bestKm = d;
                        best = v;
                    }
                }
            }
        }
        return best;
    }

    /**
     * Кратчайший по весу путь от from до to: узлы по порядку, пустой массив - пути нет.
     */
    public int[] path(int from, int to) {
        int[] prev = new int[lon.length];
        double[] dist = dijkstra(from, new int[]{to}, prev);
        if (Double.isInfinite(dist[to])) {
            return new int[0];
        }
        int count = 1;
        for (int v = to; v != from; v = prev[v]) {
            count++;
        }
        int[] path = new int[count];
        int v = to;
        for (int i = count - 1; i >= 0; i--) {
            path[i] = v;
            if (i > 0) {
                v = prev[v];
            }
        }
        return path;
    }

    /**
     * Веса кратчайших путей от from до каждой цели за один проход; бесконечность - пути нет.
     */
    public double[] weightsTo(int from, int[] targets) {
        double[] dist = dijkstra(from, targets, null);
        double[] result = new double[targets.length];
        for (int i = 0; i < targets.length; i++) {
            result[i] = dist[targets[i]];
        }
        return result;
    }

    /**
     * Длина пути в километрах (без штрафов).
     */
    public double lengthKm(int[] path) {
        double total = 0;
        for (int i = 0; i + 1 < path.length; i++) {
            total += edgeLength(path[i], path[i + 1]);
        }
        return total;
    }

    private double edgeLength(int v, int u) {
        float bestWeight = Float.MAX_VALUE;
        double length = 0;
        for (int e = start[v]; e < start[v + 1]; e++) {
            if (adj[e] == u && adjWeight[e] < bestWeight) {
                bestWeight = adjWeight[e];
                length = adjLength[e];
            }
        }
        return length;
    }

    private double[] dijkstra(int from, int[] targets, int[] prev) {
        int n = lon.length;
        double[] dist = new double[n];
        Arrays.fill(dist, Double.POSITIVE_INFINITY);
        boolean[] done = new boolean[n];
        boolean[] isTarget = new boolean[n];
        int left = 0;
        for (int t : targets) {
            if (!isTarget[t]) {
                isTarget[t] = true;
                left++;
            }
        }
        Heap heap = new Heap(n);
        dist[from] = 0;
        heap.push(from, 0);
        while (!heap.isEmpty()) {
            int v = heap.pop();
            if (done[v]) {
                continue;
            }
            done[v] = true;
            if (isTarget[v] && --left == 0) {
                break;
            }
            for (int e = start[v]; e < start[v + 1]; e++) {
                int u = adj[e];
                double d = dist[v] + adjWeight[e];
                if (d < dist[u]) {
                    dist[u] = d;
                    if (prev != null) {
                        prev[u] = v;
                    }
                    heap.push(u, d);
                }
            }
        }
        return dist;
    }

    private static long cell(double pointLon, double pointLat) {
        return key((long) Math.floor(pointLon / CELL), (long) Math.floor(pointLat / CELL));
    }

    private static long key(long x, long y) {
        return (x << 32) ^ (y & 0xffffffffL);
    }

    /** Двоичная куча пар (узел, расстояние) с ленивым удалением устаревших записей. */
    private static final class Heap {
        private int[] node;
        private double[] key;
        private int size;

        Heap(int capacity) {
            node = new int[Math.max(16, capacity / 8)];
            key = new double[node.length];
        }

        boolean isEmpty() {
            return size == 0;
        }

        void push(int v, double k) {
            if (size == node.length) {
                node = Arrays.copyOf(node, size * 2);
                key = Arrays.copyOf(key, size * 2);
            }
            int i = size++;
            while (i > 0) {
                int parent = (i - 1) / 2;
                if (key[parent] <= k) {
                    break;
                }
                node[i] = node[parent];
                key[i] = key[parent];
                i = parent;
            }
            node[i] = v;
            key[i] = k;
        }

        int pop() {
            int top = node[0];
            int lastNode = node[--size];
            double lastKey = key[size];
            int i = 0;
            while (true) {
                int child = 2 * i + 1;
                if (child >= size) {
                    break;
                }
                if (child + 1 < size && key[child + 1] < key[child]) {
                    child++;
                }
                if (key[child] >= lastKey) {
                    break;
                }
                node[i] = node[child];
                key[i] = key[child];
                i = child;
            }
            node[i] = lastNode;
            key[i] = lastKey;
            return top;
        }
    }
}
