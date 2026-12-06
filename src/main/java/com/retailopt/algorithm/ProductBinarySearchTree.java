package com.retailopt.algorithm;

import com.retailopt.model.Product;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ProductBinarySearchTree {
    private Node root;

    public void put(Product product) {
        root = put(root, product);
    }

    public Optional<Product> find(String code) {
        Node current = root;
        while (current != null) {
            int comparison = code.compareTo(current.product.code());
            if (comparison == 0) {
                return Optional.of(current.product);
            }
            current = comparison < 0 ? current.left : current.right;
        }
        return Optional.empty();
    }

    public void remove(String code) {
        root = remove(root, code);
    }

    public List<Product> inOrder() {
        List<Product> products = new ArrayList<>();
        collectInOrder(root, products);
        return List.copyOf(products);
    }

    public List<Product> codeRange(String firstCode, String lastCode) {
        if (firstCode.compareTo(lastCode) > 0) {
            throw new IllegalArgumentException("First code must not follow last code");
        }
        List<Product> products = new ArrayList<>();
        collectRange(root, firstCode, lastCode, products);
        return List.copyOf(products);
    }

    private static Node put(Node node, Product product) {
        if (node == null) {
            return new Node(product);
        }
        int comparison = product.code().compareTo(node.product.code());
        if (comparison < 0) {
            node.left = put(node.left, product);
        } else if (comparison > 0) {
            node.right = put(node.right, product);
        } else {
            node.product = product;
        }
        return node;
    }

    private static Node remove(Node node, String code) {
        if (node == null) {
            return null;
        }
        int comparison = code.compareTo(node.product.code());
        if (comparison < 0) {
            node.left = remove(node.left, code);
        } else if (comparison > 0) {
            node.right = remove(node.right, code);
        } else {
            if (node.left == null) {
                return node.right;
            }
            if (node.right == null) {
                return node.left;
            }
            Node successor = smallest(node.right);
            node.product = successor.product;
            node.right = remove(node.right, successor.product.code());
        }
        return node;
    }

    private static Node smallest(Node node) {
        while (node.left != null) {
            node = node.left;
        }
        return node;
    }

    private static void collectInOrder(Node node, List<Product> products) {
        if (node == null) {
            return;
        }
        collectInOrder(node.left, products);
        products.add(node.product);
        collectInOrder(node.right, products);
    }

    private static void collectRange(Node node, String first, String last, List<Product> products) {
        if (node == null) {
            return;
        }
        int from = first.compareTo(node.product.code());
        int to = last.compareTo(node.product.code());
        if (from < 0) {
            collectRange(node.left, first, last, products);
        }
        if (from <= 0 && to >= 0) {
            products.add(node.product);
        }
        if (to > 0) {
            collectRange(node.right, first, last, products);
        }
    }

    private static final class Node {
        private Product product;
        private Node left;
        private Node right;

        private Node(Product product) {
            this.product = product;
        }
    }
}
