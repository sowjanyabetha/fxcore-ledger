resource "kafka_topic" "risk_requested" {
  name               = "risk.requested.v1"
  partitions         = var.kafka_topic_partitions
  replication_factor = var.kafka_replication_factor

  config = {
    "retention.ms"        = tostring(var.kafka_retention_ms)
    "cleanup.policy"      = "delete"
    "min.insync.replicas" = "1"
  }

  lifecycle {
    prevent_destroy = true
  }
}

resource "kafka_topic" "risk_evaluated" {
  name               = "risk.evaluated.v1"
  partitions         = var.kafka_topic_partitions
  replication_factor = var.kafka_replication_factor

  config = {
    "retention.ms"        = tostring(var.kafka_retention_ms)
    "cleanup.policy"      = "delete"
    "min.insync.replicas" = "1"
  }

  lifecycle {
    prevent_destroy = true
  }
}