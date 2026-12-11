package com.iskycc.k8s.api;

import com.google.gson.JsonObject;
import com.iskycc.k8s.api.model.PodSummary;
import com.iskycc.k8s.api.model.ResourceSummary;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/** 公共搜索入口共享的跨 namespace 分页与名称匹配逻辑，不做唯一选择或状态过滤。 */
final class ResourceSearch {
    private ResourceSearch() { }

    static <T> List<T> search(K8sApiClient client, ResourceDefinition definition, String keyword,
                              ListOptions options, Function<JsonObject, T> mapper) {
        if (definition == null || !definition.isNamespaced()) {
            throw new IllegalArgumentException("Search requires a namespaced resource definition");
        }
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new IllegalArgumentException("Search keyword must not be blank; use listAll to list every resource");
        }
        return searchMatching(client, definition, options,
                item -> ResourceSummary.fromJson(item).getName().contains(keyword), mapper);
    }

    static <T> List<T> searchPodsByContainerName(K8sApiClient client, String containerName,
                                               ListOptions options, Function<JsonObject, T> mapper) {
        if (containerName == null || containerName.trim().isEmpty()) {
            throw new IllegalArgumentException("Container name must not be blank");
        }
        return searchMatching(client, K8sResources.PODS, options,
                item -> PodSummary.fromJson(item).getContainerNames().contains(containerName), mapper);
    }

    private static <T> List<T> searchMatching(K8sApiClient client, ResourceDefinition definition,
                                             ListOptions options, Predicate<JsonObject> predicate,
                                             Function<JsonObject, T> mapper) {
        ListOptions query = options == null ? ListOptions.builder().limit(100).build() : options;
        if (query.toQueryParameters().containsKey("continue")) {
            throw new IllegalArgumentException("Search starts at the first page; continueToken is not supported");
        }
        List<T> matches = new ArrayList<T>();
        for (JsonObject item : client.resource(definition).inAllNamespaces().listAll(query)) {
            if (predicate.test(item)) { matches.add(mapper.apply(item)); }
        }
        return matches;
    }
}
