package com.rapidxchange.adapter.grpc.proto;

import static io.grpc.MethodDescriptor.generateFullMethodName;

/**
 * <pre>
 **
 * Order lifecycle service for the RapidXchange Matching Engine.
 * Preferred over REST for low-latency, high-throughput clients.
 * All prices in integer ticks, quantities in lots (ADR-006).
 * All mutating RPCs require the Idempotency-Key metadata header.
 * </pre>
 */
@javax.annotation.Generated(
    value = "by gRPC proto compiler (version 1.65.0)",
    comments = "Source: order_service.proto")
@io.grpc.stub.annotations.GrpcGenerated
public final class OrderServiceGrpc {

  private OrderServiceGrpc() {}

  public static final java.lang.String SERVICE_NAME = "rapidxchange.trading.v1.OrderService";

  // Static method descriptors that strictly reflect the proto.
  private static volatile io.grpc.MethodDescriptor<com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest,
      com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse> getPlaceOrderMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "PlaceOrder",
      requestType = com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest.class,
      responseType = com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest,
      com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse> getPlaceOrderMethod() {
    io.grpc.MethodDescriptor<com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest, com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse> getPlaceOrderMethod;
    if ((getPlaceOrderMethod = OrderServiceGrpc.getPlaceOrderMethod) == null) {
      synchronized (OrderServiceGrpc.class) {
        if ((getPlaceOrderMethod = OrderServiceGrpc.getPlaceOrderMethod) == null) {
          OrderServiceGrpc.getPlaceOrderMethod = getPlaceOrderMethod =
              io.grpc.MethodDescriptor.<com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest, com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "PlaceOrder"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse.getDefaultInstance()))
              .setSchemaDescriptor(new OrderServiceMethodDescriptorSupplier("PlaceOrder"))
              .build();
        }
      }
    }
    return getPlaceOrderMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.rapidxchange.adapter.grpc.proto.CancelOrderRequest,
      com.rapidxchange.adapter.grpc.proto.CancelOrderResponse> getCancelOrderMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "CancelOrder",
      requestType = com.rapidxchange.adapter.grpc.proto.CancelOrderRequest.class,
      responseType = com.rapidxchange.adapter.grpc.proto.CancelOrderResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.rapidxchange.adapter.grpc.proto.CancelOrderRequest,
      com.rapidxchange.adapter.grpc.proto.CancelOrderResponse> getCancelOrderMethod() {
    io.grpc.MethodDescriptor<com.rapidxchange.adapter.grpc.proto.CancelOrderRequest, com.rapidxchange.adapter.grpc.proto.CancelOrderResponse> getCancelOrderMethod;
    if ((getCancelOrderMethod = OrderServiceGrpc.getCancelOrderMethod) == null) {
      synchronized (OrderServiceGrpc.class) {
        if ((getCancelOrderMethod = OrderServiceGrpc.getCancelOrderMethod) == null) {
          OrderServiceGrpc.getCancelOrderMethod = getCancelOrderMethod =
              io.grpc.MethodDescriptor.<com.rapidxchange.adapter.grpc.proto.CancelOrderRequest, com.rapidxchange.adapter.grpc.proto.CancelOrderResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "CancelOrder"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.rapidxchange.adapter.grpc.proto.CancelOrderRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.rapidxchange.adapter.grpc.proto.CancelOrderResponse.getDefaultInstance()))
              .setSchemaDescriptor(new OrderServiceMethodDescriptorSupplier("CancelOrder"))
              .build();
        }
      }
    }
    return getCancelOrderMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.rapidxchange.adapter.grpc.proto.BookStreamRequest,
      com.rapidxchange.adapter.grpc.proto.BookSnapshot> getStreamBookUpdatesMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "StreamBookUpdates",
      requestType = com.rapidxchange.adapter.grpc.proto.BookStreamRequest.class,
      responseType = com.rapidxchange.adapter.grpc.proto.BookSnapshot.class,
      methodType = io.grpc.MethodDescriptor.MethodType.SERVER_STREAMING)
  public static io.grpc.MethodDescriptor<com.rapidxchange.adapter.grpc.proto.BookStreamRequest,
      com.rapidxchange.adapter.grpc.proto.BookSnapshot> getStreamBookUpdatesMethod() {
    io.grpc.MethodDescriptor<com.rapidxchange.adapter.grpc.proto.BookStreamRequest, com.rapidxchange.adapter.grpc.proto.BookSnapshot> getStreamBookUpdatesMethod;
    if ((getStreamBookUpdatesMethod = OrderServiceGrpc.getStreamBookUpdatesMethod) == null) {
      synchronized (OrderServiceGrpc.class) {
        if ((getStreamBookUpdatesMethod = OrderServiceGrpc.getStreamBookUpdatesMethod) == null) {
          OrderServiceGrpc.getStreamBookUpdatesMethod = getStreamBookUpdatesMethod =
              io.grpc.MethodDescriptor.<com.rapidxchange.adapter.grpc.proto.BookStreamRequest, com.rapidxchange.adapter.grpc.proto.BookSnapshot>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.SERVER_STREAMING)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "StreamBookUpdates"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.rapidxchange.adapter.grpc.proto.BookStreamRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.rapidxchange.adapter.grpc.proto.BookSnapshot.getDefaultInstance()))
              .setSchemaDescriptor(new OrderServiceMethodDescriptorSupplier("StreamBookUpdates"))
              .build();
        }
      }
    }
    return getStreamBookUpdatesMethod;
  }

  /**
   * Creates a new async stub that supports all call types for the service
   */
  public static OrderServiceStub newStub(io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<OrderServiceStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<OrderServiceStub>() {
        @java.lang.Override
        public OrderServiceStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new OrderServiceStub(channel, callOptions);
        }
      };
    return OrderServiceStub.newStub(factory, channel);
  }

  /**
   * Creates a new blocking-style stub that supports unary and streaming output calls on the service
   */
  public static OrderServiceBlockingStub newBlockingStub(
      io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<OrderServiceBlockingStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<OrderServiceBlockingStub>() {
        @java.lang.Override
        public OrderServiceBlockingStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new OrderServiceBlockingStub(channel, callOptions);
        }
      };
    return OrderServiceBlockingStub.newStub(factory, channel);
  }

  /**
   * Creates a new ListenableFuture-style stub that supports unary calls on the service
   */
  public static OrderServiceFutureStub newFutureStub(
      io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<OrderServiceFutureStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<OrderServiceFutureStub>() {
        @java.lang.Override
        public OrderServiceFutureStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new OrderServiceFutureStub(channel, callOptions);
        }
      };
    return OrderServiceFutureStub.newStub(factory, channel);
  }

  /**
   * <pre>
   **
   * Order lifecycle service for the RapidXchange Matching Engine.
   * Preferred over REST for low-latency, high-throughput clients.
   * All prices in integer ticks, quantities in lots (ADR-006).
   * All mutating RPCs require the Idempotency-Key metadata header.
   * </pre>
   */
  public interface AsyncService {

    /**
     * <pre>
     ** Submit a new order. Idempotent on Idempotency-Key. 
     * </pre>
     */
    default void placeOrder(com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest request,
        io.grpc.stub.StreamObserver<com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getPlaceOrderMethod(), responseObserver);
    }

    /**
     * <pre>
     ** Cancel a resting order. Idempotent on Idempotency-Key. 
     * </pre>
     */
    default void cancelOrder(com.rapidxchange.adapter.grpc.proto.CancelOrderRequest request,
        io.grpc.stub.StreamObserver<com.rapidxchange.adapter.grpc.proto.CancelOrderResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getCancelOrderMethod(), responseObserver);
    }

    /**
     * <pre>
     **
     * Server-streaming: subscribe to real-time order book updates for a symbol.
     * The server pushes a snapshot every ~250ms while the stream is open.
     * </pre>
     */
    default void streamBookUpdates(com.rapidxchange.adapter.grpc.proto.BookStreamRequest request,
        io.grpc.stub.StreamObserver<com.rapidxchange.adapter.grpc.proto.BookSnapshot> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getStreamBookUpdatesMethod(), responseObserver);
    }
  }

  /**
   * Base class for the server implementation of the service OrderService.
   * <pre>
   **
   * Order lifecycle service for the RapidXchange Matching Engine.
   * Preferred over REST for low-latency, high-throughput clients.
   * All prices in integer ticks, quantities in lots (ADR-006).
   * All mutating RPCs require the Idempotency-Key metadata header.
   * </pre>
   */
  public static abstract class OrderServiceImplBase
      implements io.grpc.BindableService, AsyncService {

    @java.lang.Override public final io.grpc.ServerServiceDefinition bindService() {
      return OrderServiceGrpc.bindService(this);
    }
  }

  /**
   * A stub to allow clients to do asynchronous rpc calls to service OrderService.
   * <pre>
   **
   * Order lifecycle service for the RapidXchange Matching Engine.
   * Preferred over REST for low-latency, high-throughput clients.
   * All prices in integer ticks, quantities in lots (ADR-006).
   * All mutating RPCs require the Idempotency-Key metadata header.
   * </pre>
   */
  public static final class OrderServiceStub
      extends io.grpc.stub.AbstractAsyncStub<OrderServiceStub> {
    private OrderServiceStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected OrderServiceStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new OrderServiceStub(channel, callOptions);
    }

    /**
     * <pre>
     ** Submit a new order. Idempotent on Idempotency-Key. 
     * </pre>
     */
    public void placeOrder(com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest request,
        io.grpc.stub.StreamObserver<com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getPlaceOrderMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     * <pre>
     ** Cancel a resting order. Idempotent on Idempotency-Key. 
     * </pre>
     */
    public void cancelOrder(com.rapidxchange.adapter.grpc.proto.CancelOrderRequest request,
        io.grpc.stub.StreamObserver<com.rapidxchange.adapter.grpc.proto.CancelOrderResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getCancelOrderMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     * <pre>
     **
     * Server-streaming: subscribe to real-time order book updates for a symbol.
     * The server pushes a snapshot every ~250ms while the stream is open.
     * </pre>
     */
    public void streamBookUpdates(com.rapidxchange.adapter.grpc.proto.BookStreamRequest request,
        io.grpc.stub.StreamObserver<com.rapidxchange.adapter.grpc.proto.BookSnapshot> responseObserver) {
      io.grpc.stub.ClientCalls.asyncServerStreamingCall(
          getChannel().newCall(getStreamBookUpdatesMethod(), getCallOptions()), request, responseObserver);
    }
  }

  /**
   * A stub to allow clients to do synchronous rpc calls to service OrderService.
   * <pre>
   **
   * Order lifecycle service for the RapidXchange Matching Engine.
   * Preferred over REST for low-latency, high-throughput clients.
   * All prices in integer ticks, quantities in lots (ADR-006).
   * All mutating RPCs require the Idempotency-Key metadata header.
   * </pre>
   */
  public static final class OrderServiceBlockingStub
      extends io.grpc.stub.AbstractBlockingStub<OrderServiceBlockingStub> {
    private OrderServiceBlockingStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected OrderServiceBlockingStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new OrderServiceBlockingStub(channel, callOptions);
    }

    /**
     * <pre>
     ** Submit a new order. Idempotent on Idempotency-Key. 
     * </pre>
     */
    public com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse placeOrder(com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getPlaceOrderMethod(), getCallOptions(), request);
    }

    /**
     * <pre>
     ** Cancel a resting order. Idempotent on Idempotency-Key. 
     * </pre>
     */
    public com.rapidxchange.adapter.grpc.proto.CancelOrderResponse cancelOrder(com.rapidxchange.adapter.grpc.proto.CancelOrderRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getCancelOrderMethod(), getCallOptions(), request);
    }

    /**
     * <pre>
     **
     * Server-streaming: subscribe to real-time order book updates for a symbol.
     * The server pushes a snapshot every ~250ms while the stream is open.
     * </pre>
     */
    public java.util.Iterator<com.rapidxchange.adapter.grpc.proto.BookSnapshot> streamBookUpdates(
        com.rapidxchange.adapter.grpc.proto.BookStreamRequest request) {
      return io.grpc.stub.ClientCalls.blockingServerStreamingCall(
          getChannel(), getStreamBookUpdatesMethod(), getCallOptions(), request);
    }
  }

  /**
   * A stub to allow clients to do ListenableFuture-style rpc calls to service OrderService.
   * <pre>
   **
   * Order lifecycle service for the RapidXchange Matching Engine.
   * Preferred over REST for low-latency, high-throughput clients.
   * All prices in integer ticks, quantities in lots (ADR-006).
   * All mutating RPCs require the Idempotency-Key metadata header.
   * </pre>
   */
  public static final class OrderServiceFutureStub
      extends io.grpc.stub.AbstractFutureStub<OrderServiceFutureStub> {
    private OrderServiceFutureStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected OrderServiceFutureStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new OrderServiceFutureStub(channel, callOptions);
    }

    /**
     * <pre>
     ** Submit a new order. Idempotent on Idempotency-Key. 
     * </pre>
     */
    public com.google.common.util.concurrent.ListenableFuture<com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse> placeOrder(
        com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getPlaceOrderMethod(), getCallOptions()), request);
    }

    /**
     * <pre>
     ** Cancel a resting order. Idempotent on Idempotency-Key. 
     * </pre>
     */
    public com.google.common.util.concurrent.ListenableFuture<com.rapidxchange.adapter.grpc.proto.CancelOrderResponse> cancelOrder(
        com.rapidxchange.adapter.grpc.proto.CancelOrderRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getCancelOrderMethod(), getCallOptions()), request);
    }
  }

  private static final int METHODID_PLACE_ORDER = 0;
  private static final int METHODID_CANCEL_ORDER = 1;
  private static final int METHODID_STREAM_BOOK_UPDATES = 2;

  private static final class MethodHandlers<Req, Resp> implements
      io.grpc.stub.ServerCalls.UnaryMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.ServerStreamingMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.ClientStreamingMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.BidiStreamingMethod<Req, Resp> {
    private final AsyncService serviceImpl;
    private final int methodId;

    MethodHandlers(AsyncService serviceImpl, int methodId) {
      this.serviceImpl = serviceImpl;
      this.methodId = methodId;
    }

    @java.lang.Override
    @java.lang.SuppressWarnings("unchecked")
    public void invoke(Req request, io.grpc.stub.StreamObserver<Resp> responseObserver) {
      switch (methodId) {
        case METHODID_PLACE_ORDER:
          serviceImpl.placeOrder((com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest) request,
              (io.grpc.stub.StreamObserver<com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse>) responseObserver);
          break;
        case METHODID_CANCEL_ORDER:
          serviceImpl.cancelOrder((com.rapidxchange.adapter.grpc.proto.CancelOrderRequest) request,
              (io.grpc.stub.StreamObserver<com.rapidxchange.adapter.grpc.proto.CancelOrderResponse>) responseObserver);
          break;
        case METHODID_STREAM_BOOK_UPDATES:
          serviceImpl.streamBookUpdates((com.rapidxchange.adapter.grpc.proto.BookStreamRequest) request,
              (io.grpc.stub.StreamObserver<com.rapidxchange.adapter.grpc.proto.BookSnapshot>) responseObserver);
          break;
        default:
          throw new AssertionError();
      }
    }

    @java.lang.Override
    @java.lang.SuppressWarnings("unchecked")
    public io.grpc.stub.StreamObserver<Req> invoke(
        io.grpc.stub.StreamObserver<Resp> responseObserver) {
      switch (methodId) {
        default:
          throw new AssertionError();
      }
    }
  }

  public static final io.grpc.ServerServiceDefinition bindService(AsyncService service) {
    return io.grpc.ServerServiceDefinition.builder(getServiceDescriptor())
        .addMethod(
          getPlaceOrderMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.rapidxchange.adapter.grpc.proto.PlaceOrderRequest,
              com.rapidxchange.adapter.grpc.proto.PlaceOrderResponse>(
                service, METHODID_PLACE_ORDER)))
        .addMethod(
          getCancelOrderMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.rapidxchange.adapter.grpc.proto.CancelOrderRequest,
              com.rapidxchange.adapter.grpc.proto.CancelOrderResponse>(
                service, METHODID_CANCEL_ORDER)))
        .addMethod(
          getStreamBookUpdatesMethod(),
          io.grpc.stub.ServerCalls.asyncServerStreamingCall(
            new MethodHandlers<
              com.rapidxchange.adapter.grpc.proto.BookStreamRequest,
              com.rapidxchange.adapter.grpc.proto.BookSnapshot>(
                service, METHODID_STREAM_BOOK_UPDATES)))
        .build();
  }

  private static abstract class OrderServiceBaseDescriptorSupplier
      implements io.grpc.protobuf.ProtoFileDescriptorSupplier, io.grpc.protobuf.ProtoServiceDescriptorSupplier {
    OrderServiceBaseDescriptorSupplier() {}

    @java.lang.Override
    public com.google.protobuf.Descriptors.FileDescriptor getFileDescriptor() {
      return com.rapidxchange.adapter.grpc.proto.OrderServiceProto.getDescriptor();
    }

    @java.lang.Override
    public com.google.protobuf.Descriptors.ServiceDescriptor getServiceDescriptor() {
      return getFileDescriptor().findServiceByName("OrderService");
    }
  }

  private static final class OrderServiceFileDescriptorSupplier
      extends OrderServiceBaseDescriptorSupplier {
    OrderServiceFileDescriptorSupplier() {}
  }

  private static final class OrderServiceMethodDescriptorSupplier
      extends OrderServiceBaseDescriptorSupplier
      implements io.grpc.protobuf.ProtoMethodDescriptorSupplier {
    private final java.lang.String methodName;

    OrderServiceMethodDescriptorSupplier(java.lang.String methodName) {
      this.methodName = methodName;
    }

    @java.lang.Override
    public com.google.protobuf.Descriptors.MethodDescriptor getMethodDescriptor() {
      return getServiceDescriptor().findMethodByName(methodName);
    }
  }

  private static volatile io.grpc.ServiceDescriptor serviceDescriptor;

  public static io.grpc.ServiceDescriptor getServiceDescriptor() {
    io.grpc.ServiceDescriptor result = serviceDescriptor;
    if (result == null) {
      synchronized (OrderServiceGrpc.class) {
        result = serviceDescriptor;
        if (result == null) {
          serviceDescriptor = result = io.grpc.ServiceDescriptor.newBuilder(SERVICE_NAME)
              .setSchemaDescriptor(new OrderServiceFileDescriptorSupplier())
              .addMethod(getPlaceOrderMethod())
              .addMethod(getCancelOrderMethod())
              .addMethod(getStreamBookUpdatesMethod())
              .build();
        }
      }
    }
    return result;
  }
}
