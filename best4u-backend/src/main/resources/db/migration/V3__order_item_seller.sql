-- Lets a seller see and be told about the orders that contain their products.
alter table order_item add column seller_id bigint;
update order_item i set seller_id = p.seller_id from product p where p.id = i.product_id;
create index idx_order_item_seller on order_item (seller_id);
