variable "kafka_bootstrap_servers" {
  description = "Kafka broker bootstrap server addresses"
  type        = list(string)
  default     = ["localhost:9092"]
}

variable "kafka_topic_partitions" {
  description = "Number of partitions per Kafka topic"
  type        = number
  default     = 3

  validation {
    condition = (
      var.kafka_topic_partitions >= 1 &&
      floor(var.kafka_topic_partitions) == var.kafka_topic_partitions
    )
    error_message = "Partition count must be a positive integer."
  }
}

variable "kafka_replication_factor" {
  description = "Replication factor for Kafka topics"
  type        = number
  default     = 1

  validation {
    condition = (
      var.kafka_replication_factor >= 1 &&
      floor(var.kafka_replication_factor) == var.kafka_replication_factor
    )
    error_message = "Replication factor must be a positive integer."
  }
}

variable "kafka_retention_ms" {
  description = "Kafka message retention period in milliseconds"
  type        = number
  default     = 604800000
}