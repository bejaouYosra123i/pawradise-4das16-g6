import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { API } from '../../../core/api.config';

@Injectable({ providedIn: 'root' })
export class RabbitmqApiService {
  private http = inject(HttpClient);

  declareQueue(queueName: string) {
    return this.http.put(`${API.rabbitmq}/queues/%2F/${queueName}`, { durable: true });
  }

  bindQueue(queueName: string, exchange: string, routingKey: string) {
    return this.http.post(`${API.rabbitmq}/bindings/%2F/e/${exchange}/q/${queueName}`, { routing_key: routingKey });
  }

  getMessages(queueName: string, count = 10) {
    return this.http.post<any[]>(`${API.rabbitmq}/queues/%2F/${queueName}/get`, {
      count, ackmode: 'ack_requeue_true', encoding: 'auto',
    });
  }
}
