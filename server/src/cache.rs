use std::collections::HashMap;
use std::hash::Hash;
use std::time::{Duration, Instant};

struct CacheEntry<T> {
    value: T,
    expires_at: Instant,
}

pub struct TtlCache<K, V> {
    store: HashMap<K, CacheEntry<V>>,
    ttl: Duration,
    max_entries: usize,
}

impl<K: Eq + Hash + Clone, V: Clone> TtlCache<K, V> {
    pub fn new(ttl: Duration, max_entries: usize) -> Self {
        Self {
            store: HashMap::new(),
            ttl,
            max_entries,
        }
    }

    pub fn get(&mut self, key: &K) -> Option<V> {
        let expired = self
            .store
            .get(key)
            .map(|entry| Instant::now() > entry.expires_at)
            .unwrap_or(false);
        if expired {
            self.store.remove(key);
            return None;
        }
        self.store.get(key).map(|entry| entry.value.clone())
    }

    pub fn set(&mut self, key: K, value: V) {
        if self.store.len() >= self.max_entries && !self.store.contains_key(&key) {
            if let Some(oldest) = self.store.keys().next().cloned() {
                self.store.remove(&oldest);
            }
        }
        self.store.insert(
            key,
            CacheEntry {
                value,
                expires_at: Instant::now() + self.ttl,
            },
        );
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::thread;

    #[test]
    fn returns_value_before_ttl() {
        let mut cache = TtlCache::new(Duration::from_millis(80), 8);
        cache.set("a", 1);
        assert_eq!(cache.get(&"a"), Some(1));
    }

    #[test]
    fn expires_after_ttl() {
        let mut cache = TtlCache::new(Duration::from_millis(20), 8);
        cache.set("a", 1);
        thread::sleep(Duration::from_millis(40));
        assert_eq!(cache.get(&"a"), None);
    }

    #[test]
    fn evicts_when_full() {
        let mut cache = TtlCache::new(Duration::from_secs(30), 1);
        cache.set("a", 1);
        cache.set("b", 2);
        assert_eq!(cache.get(&"b"), Some(2));
        assert_eq!(cache.store.len(), 1);
    }
}
