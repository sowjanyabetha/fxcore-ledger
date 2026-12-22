output "risk_requested_topic" {
  description = "Kafka topic for risk evaluation requests"
  value       = kafka_topic.risk_requested.name
}

output "risk_evaluated_topic" {
  description = "Kafka topic for risk evaluation results"
  value       = kafka_topic.risk_evaluated.name
}

output "kafka_topic_partitions" {
  description = "Partition count for application topics"
  value = {
    risk_requested = kafka_topic.risk_requested.partitions
    risk_evaluated = kafka_topic.risk_evaluated.partitions
  }
}