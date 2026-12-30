package com.erp.inventory.infrastructure;

import com.erp.inventory.application.StockPort;
import com.erp.inventory.domain.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.List;
import java.util.function.Supplier;

// RTM: FR-05, FR-06, G01, G05, I01
@Repository
@Profile("inventory")
public class JdbcStockPort implements StockPort {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final MovementCodec codec;
    private final ApplicationEventPublisher events;
    public JdbcStockPort(JdbcTemplate db,TransactionTemplate tx,MovementCodec codec,ApplicationEventPublisher events){
        this.db=db;this.tx=tx;this.codec=codec;this.events=events;
        db.execute("create table if not exists write_lock(id int primary key)");
        db.update("merge into write_lock key(id) values(1)");
        db.execute("create table if not exists balances(sku varchar(40), wh varchar(12), units int check(units>=0),"+
            "held int check(held>=0 and held<=units), amount decimal(24,2) check(amount>=0), primary key(sku,wh))");
        db.execute("create table if not exists entries(id bigint generated always as identity primary key,"+
            "doc varchar(48),kind varchar(12),subid varchar(49),payload clob,unique(doc,kind,subid))");
        for(Goods g:Goods.ALL) for(String wh:List.of("MAIN","BOOTH")){
            db.update("insert into balances select ?,?,0,0,0 where not exists (select 1 from balances where sku=? and wh=?)",
                g.sku(),wh,g.sku(),wh);
        }
    }
    // RTM: FR-06, V03. Single local writer serializes paired transfers; reads remain concurrent.
    public <T> T atomic(Supplier<T> work){
        return tx.execute(s -> {
            db.queryForObject("select id from write_lock where id=1 for update",Integer.class);
            return work.get();
        });
    }
    public Balance balance(String sku,String wh){
        return db.queryForObject("select units,held,amount from balances where sku=? and wh=?",
            (r,i)->new Balance(r.getInt(1),r.getInt(2),r.getBigDecimal(3)),sku,wh);
    }
    public List<Stock> snapshot(){
        return db.query("select sku,wh,units,held,amount from balances",(r,i)->
            Stock.of(Goods.find(r.getString(1)),r.getString(2),new Balance(r.getInt(3),r.getInt(4),r.getBigDecimal(5))));
    }
    public List<Movement> history(String doc){
        String filter=doc==null?"":"where doc=?";
        return db.query("select payload from entries "+filter+" order by id desc",
            (r,i)->codec.decode(r.getString(1)),doc==null?new Object[0]:new Object[]{doc});
    }
    // RTM: FR-05, G06, V10
    public void append(Movement m){
        Command c=m.command();
        var b=m.after();
        if(db.update("update balances set units=?,held=?,amount=? where sku=? and wh=?",
            b.onHand(),b.reserved(),b.value(),c.sku(),c.warehouse())!=1) throw new IllegalStateException();
        db.update("insert into entries(doc,kind,subid,payload) values(?,?,?,?)",
                c.documentNo(),m.action().name(),c.requestId()==null?"":c.requestId(),codec.encode(m));
        events.publishEvent(m);
    }
}
