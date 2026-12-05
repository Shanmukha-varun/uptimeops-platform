output "k8s_node_public_ip" {
  value = aws_instance.uptimeops_k8s_node.public_ip
}
