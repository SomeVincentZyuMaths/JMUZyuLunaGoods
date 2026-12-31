package com.erp.inventory;

import com.erp.inventory.application.*;
import com.erp.inventory.domain.*;
import com.erp.inventory.infrastructure.LowStockObserver;
import com.erp.common.Problem;
import com.erp.finance.FinanceService;
import com.erp.common.Rows.Entry;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.event.TransactionalEventListener;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.erp.inventory.domain.Action.*;

@SpringBootTest(properties={"spring.profiles.active=inventory","luna.key=test-only","luna.db=mem:luna","luna.demo=false"})
@Import(StockTest.CommitProbe.class)
class StockTest {
    static class CommitProbe {
        final List<Movement> seen=new CopyOnWriteArrayList<>();
        @TransactionalEventListener public void committed(Movement movement){seen.add(movement);}
    }
    @Autowired CommitProbe probe;
    @Autowired InventoryService inv;
    @Autowired StockQueryService query;
    @Autowired LowStockObserver observer;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper mapper;
    String sku="JMU-001";
    @BeforeEach void reset(){
        probe.seen.clear();
        db.update("delete from entries");
        db.update("update balances set units=0,held=0,amount=0");
    }
    Command c(String doc,int n){return new Command(doc,sku,"MAIN",n,new BigDecimal("8.00"));}
    Movement run(Action a,String id,int qty){return inv.execute(a,c(id,qty),"test");}
    Stock s(){return query.stock(sku,"MAIN");}

    @Test void duplicateReserve(){
        run(INBOUND,"in",5);Movement first=run(RESERVE,"a",3);
        assertEquals(first,run(RESERVE,"a",3));assertEquals(1,query.ledger("a").size());
        assertEquals(2,s().available());assertEquals(5,s().onHand());
    }
    @Test void changedPayload(){
        run(INBOUND,"in",5);assertEquals(409,assertThrows(Problem.class,()->run(INBOUND,"in",6)).status);
        assertEquals(5,s().onHand());
    }
    @Test void noOverRelease(){
        run(INBOUND,"in",8);run(RESERVE,"a",2);run(RESERVE,"b",4);
        assertThrows(Problem.class,()->run(RELEASE,"a",3));
        run(RELEASE,"a",1);run(RELEASE,"a",1);
        assertEquals(5,s().reserved());
    }
    @Test void cannotBorrowOrder(){
        run(INBOUND,"in",5);run(RESERVE,"a",2);
        assertThrows(Problem.class,()->run(OUTBOUND,"b",1));assertEquals(5,s().onHand());
    }
    @Test void cannotSpendAnotherReservation(){
        run(INBOUND,"in",8);run(RESERVE,"a",2);run(RESERVE,"b",4);
        run(OUTBOUND,"a",1);
        for(Action action:List.of(OUTBOUND,RELEASE)){
            var request=new Command("a",sku,"MAIN",2,null,null,null,"second");
            assertEquals(409,assertThrows(Problem.class,()->inv.execute(action,request,"test")).status);
        }
        assertEquals(5,s().reserved());assertEquals(2,query.ledger("a").size());
        assertEquals(1,query.ledger("b").size());
        run(OUTBOUND,"b",4);assertEquals(1,s().reserved());
    }
    @Test void shipReplay(){
        run(INBOUND,"in",5);run(RESERVE,"a",2);run(OUTBOUND,"a",2);run(OUTBOUND,"a",2);
        assertEquals(3,s().available());assertEquals(0,s().reserved());assertEquals(3,query.ledger(null).size());
    }
    @Test void transferPreservesBoth(){
        run(INBOUND,"in",10);run(TRANSFER,"t",4);run(TRANSFER,"t",4);
        var dest=query.stock(sku,"BOOTH");
        assertEquals(10,s().onHand()+dest.onHand());assertEquals(new BigDecimal("80.00"),s().value().add(dest.value()));
        assertEquals(2,query.ledger("t").size());
    }
    @Test void transferCannotSpendHeld(){
        run(INBOUND,"in",5);run(RESERVE,"a",4);
        assertThrows(Problem.class,()->run(TRANSFER,"t",2));assertTrue(query.ledger("t").isEmpty());
    }
    @Test void countProtectsReservations(){
        run(INBOUND,"in",5);run(RESERVE,"a",3);
        assertThrows(Problem.class,()->run(COUNT,"x",2));run(COUNT,"y",4);
        assertEquals(1,s().available());
    }
    @Test void refuseInvalid(){
        assertThrows(Problem.class,()->run(INBOUND,"p",0));
        assertThrows(Problem.class,()->inv.execute(INBOUND,new Command("z",sku,"MAIN",1,new BigDecimal("0.999")),"t"));
        assertThrows(Problem.class,()->query.stock("fake","MAIN"));
    }
    @Test void countNeedsExplicitQuantity() throws Exception {
        var missing=mapper.readValue("{\"documentNo\":\"a\",\"sku\":\"JMU-001\",\"warehouse\":\"MAIN\"}",Command.class);
        assertThrows(Problem.class,()->inv.execute(COUNT,missing,"test"));
    }
    @Test void partialShipmentIds(){
        run(INBOUND,"in",4);run(RESERVE,"o",4);
        for(String id:List.of("a","a","b"))inv.execute(OUTBOUND,new Command("o",sku,"MAIN",2,null,null,null,id),"test");
        assertEquals(0,s().reserved());assertEquals(0,s().onHand());assertEquals(3,query.ledger("o").size());
    }
    @Test void alarmAfterCommit(){
        long before=observer.count();run(INBOUND,"i",13);run(RESERVE,"a",1);run(RESERVE,"a",1);
        assertTrue(s().low());assertEquals(before+1,observer.count());
    }
    @Test void commitPayloadOnlyOnce(){
        Movement received=run(INBOUND,"event",13);run(INBOUND,"event",13);
        assertEquals(List.of(received),probe.seen);
        var m=probe.seen.get(0);
        assertEquals(sku,m.command().sku());assertEquals(13,m.command().quantity());
        assertEquals("event",m.command().documentNo());assertEquals("test",m.operator());
        assertNotNull(m.time());assertEquals(0,m.before().onHand());assertEquals(13,m.after().onHand());
        long before=observer.count();
        db.update("update balances set units=1000000000 where wh='BOOTH' and sku=?",sku);
        assertThrows(Problem.class,()->run(TRANSFER,"fail",1));
        assertEquals(List.of(received),probe.seen);assertEquals(before,observer.count());
        assertEquals(13,s().onHand());
    }
    @Test void rollbackBothSides(){
        run(INBOUND,"in",10);
        db.update("update balances set units=1000000000 where wh='BOOTH' and sku=?",sku);
        assertThrows(Problem.class,()->run(TRANSFER,"t",1));
        assertEquals(10,s().onHand());assertTrue(query.ledger("t").isEmpty());
    }
    @Test void snapshotCost(){
        run(INBOUND,"in",2);run(RESERVE,"a",1);run(OUTBOUND,"a",1);
        inv.execute(INBOUND,new Command("late",sku,"MAIN",5,new BigDecimal("20.00")),"test");
        assertEquals(new BigDecimal("8.00"),FinanceService.summarize(
            query.ledger("a").stream().map(m->mapper.convertValue(m,Entry.class)).toList()).cost());
    }
    @Test void roundingExhaustsCost(){
        run(INBOUND,"in",2);inv.execute(INBOUND,new Command("extra",sku,"MAIN",1,new BigDecimal("8.01")),"t");
        for(String id:List.of("a","b","c")){run(RESERVE,id,1);run(OUTBOUND,id,1);}
        assertEquals(new BigDecimal("0.00"),s().value());
    }
    @Test void ledgerReconcilesBalances(){
        run(INBOUND,"in",10);run(RESERVE,"o",4);run(RELEASE,"o",1);
        run(OUTBOUND,"o",3);run(COUNT,"c",9);run(TRANSFER,"t",5);
        var replay=new HashMap<String,Balance>();
        var rows=new ArrayList<>(query.ledger(null));Collections.reverse(rows);
        for(var row:rows){
            assertEquals(replay.getOrDefault(row.command().warehouse(),new Balance(0,0,new BigDecimal("0.00"))),row.before());
            assertEquals("test",row.operator());assertNotNull(row.time());
            replay.put(row.command().warehouse(),row.after());
        }
        for(var entry:replay.entrySet()){
            Stock stock=query.stock(sku,entry.getKey());
            assertEquals(entry.getValue(),new Balance(stock.onHand(),stock.reserved(),stock.value()));
            assertEquals(stock.onHand()-stock.reserved(),stock.available());
        }
        assertEquals(7,rows.size());
    }
    @Test void partialReleaseIds(){
        run(INBOUND,"in",5);run(RESERVE,"o",4);
        for(String id:List.of("a","a","b"))inv.execute(RELEASE,new Command("o",sku,"MAIN",1,null,null,null,id),"test");
        assertEquals(2,s().reserved());
        assertThrows(Problem.class,()->inv.execute(RELEASE,new Command("o",sku,"MAIN",2,null,null,null,"a"),"test"));
    }
    // DSH sales review: a completed pickup cannot be cancelled.
    @Test void cancelAfterPickup(){
        run(INBOUND,"in",5);run(RESERVE,"paid",2);
        run(OUTBOUND,"paid",2);run(OUTBOUND,"paid",2);
        assertEquals(409,assertThrows(Problem.class,()->run(RELEASE,"paid",1)).status);
        assertEquals(2,query.ledger("paid").size());
        assertEquals(3,s().available());assertEquals(0,s().reserved());
    }
    @Test void lastItem() throws Exception{race(false);}
    @Test void simultaneousRetries() throws Exception{race(true);}
    void race(boolean retry) throws Exception {
        run(INBOUND,"in",1);var gate=new CountDownLatch(1);
        ExecutorService workers=Executors.newFixedThreadPool(16);
        try{
            var jobs=new ArrayList<Future<Boolean>>();
            for(int i=0;i<16;i++){
                String id=retry?"same":"r"+i;
                jobs.add(workers.submit(()->{
                    gate.await();
                    try{run(RESERVE,id,1);return true;}
                    catch(Problem e){assertEquals(409,e.status);return false;}
                }));
            }
            gate.countDown();int successes=0;
            for(var f:jobs) if(f.get(15,TimeUnit.SECONDS))successes++;
            assertEquals(retry?16:1,successes);assertEquals(0,s().available());
            assertEquals(2,query.ledger(null).size());
            System.out.println("requests=16 retry="+retry+" successfulResponses="+successes+" reservations=1 available=0");
        } finally {workers.shutdownNow();}
    }
}
