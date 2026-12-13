package CarCareBackend.src.main.java.carcare.config;


import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class Cache {

    private final static Lock cacheLock=new ReentrantLock();
    private static final long TTL_SECONDS=60;
    private static final int MAX_SIZE=500;
    private final static LinkedHashMap<String,ResponseNode> cache=new LinkedHashMap<>(16,0.75f,true);

    private record ResponseNode(Object obj,Instant expiresAt){}

    public Cache(){}

    public static Object getCached(String key){
        cacheLock.lock();
        try {
            ResponseNode node=cache.get(key);
            if (node==null) return null;
            if (node.expiresAt().isBefore(Instant.now())) {
                cache.remove(key);
                return null;
            }
            return node.obj();
        } finally {
            cacheLock.unlock();
        }

    }

    public static void addCache(String key,Object responseBody){
        cacheLock.lock();
        try {
            cache.put(key, new ResponseNode(responseBody, Instant.now().plusSeconds(TTL_SECONDS)));
            if (cache.size()>MAX_SIZE) {
                String eldest=cache.keySet().iterator().next();
                cache.remove(eldest);
            }
        }
        finally {
            cacheLock.unlock();
        }
    }


    public static void remove(String key){
        cacheLock.lock();
        try {
            cache.remove(key);
        } finally {
            cacheLock.unlock();
        }
    }




}
