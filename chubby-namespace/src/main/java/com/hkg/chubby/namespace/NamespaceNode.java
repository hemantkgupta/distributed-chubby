package com.hkg.chubby.namespace;

import com.hkg.chubby.common.NodeKind;
import com.hkg.chubby.common.NodeVersion;
import com.hkg.chubby.common.PathName;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public record NamespaceNode(
        PathName path,
        NodeKind kind,
        Optional<PathName> parent,
        NodeVersion version,
        long createdAtMillis,
        long modifiedAtMillis,
        byte[] data,
        Map<String, String> acl,
        Set<String> childNames) {

    public NamespaceNode {
        parent = parent == null ? Optional.empty() : parent;
        data = data == null ? new byte[0] : data.clone();
        acl = Map.copyOf(acl == null ? Map.of() : acl);
        childNames = Set.copyOf(childNames == null ? Set.of() : childNames);
    }

    public static NamespaceNode root(long nowMillis) {
        return new NamespaceNode(
                PathName.ROOT,
                NodeKind.DIRECTORY,
                Optional.empty(),
                NodeVersion.ZERO,
                nowMillis,
                nowMillis,
                new byte[0],
                Map.of(),
                Set.of());
    }

    public byte[] data() {
        return data.clone();
    }

    public NamespaceNode withData(byte[] newData, long nowMillis) {
        return new NamespaceNode(path, kind, parent, version.next(), createdAtMillis, nowMillis,
                newData, acl, childNames);
    }

    public NamespaceNode withAddedChild(String childName, long nowMillis) {
        LinkedHashSet<String> children = new LinkedHashSet<>(childNames);
        children.add(childName);
        return new NamespaceNode(path, kind, parent, version.next(), createdAtMillis, nowMillis,
                data, acl, children);
    }

    public NamespaceNode withRemovedChild(String childName, long nowMillis) {
        LinkedHashSet<String> children = new LinkedHashSet<>(childNames);
        children.remove(childName);
        return new NamespaceNode(path, kind, parent, version.next(), createdAtMillis, nowMillis,
                data, acl, children);
    }

    public NamespaceNode withMetadataTouch(long nowMillis) {
        return new NamespaceNode(path, kind, parent, version.next(), createdAtMillis, nowMillis,
                data, new LinkedHashMap<>(acl), childNames);
    }
}
