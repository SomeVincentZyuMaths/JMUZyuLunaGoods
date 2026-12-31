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
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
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
    Movement run(Action a,String id,int qty){return inv.execute(a,a==COUNT?count(id,qty,s().version()):c(id,qty),"test");}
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
    Command count(String doc,int quantity,long revision){
        return new Command(doc,sku,"MAIN",quantity,null,null,null,null,revision);
    }
    @Test void staleCountAndReplay(){
        run(INBOUND,"in",10);run(RESERVE,"sale",2);
        long old=s().version();
        run(OUTBOUND,"sale",2);
        var stale=count("stale",10,old);
        assertEquals(409,assertThrows(Problem.class,()->inv.execute(COUNT,stale,"test")).status);
        assertEquals(8,s().onHand());assertTrue(query.ledger("stale").isEmpty());
        run(INBOUND,"replacement",2);
        assertEquals(10,s().onHand());
        assertEquals(409,assertThrows(Problem.class,()->inv.execute(COUNT,stale,"test")).status);
        Command current=count("current",9,s().version());
        var saved=inv.execute(COUNT,current,"test");
        long version=s().version();
        assertEquals(saved,inv.execute(COUNT,current,"test"));
        assertEquals(version,s().version());assertEquals(1,query.ledger("current").size());
        assertEquals(400,assertThrows(Problem.class,()->inv.execute(COUNT,c("missing",8),"test")).status);
    }
    @Test void countAboveMovementLimit(){
        run(INBOUND,"large",1000000);run(INBOUND,"more",2);
        run(COUNT,"recount",1000001);
        assertEquals(1000001,s().onHand());
        assertEquals(new BigDecimal("8000008.00"),s().value());
        assertThrows(Problem.class,()->run(INBOUND,"tooMany",1000001));
        assertThrows(Problem.class,()->run(COUNT,"tooHigh",1000000001));
    }
    @Test void lifetimeUnits(){
        var entry=new Entry("OUTBOUND",new com.erp.common.Rows.Line("unit",sku,"MAIN",1000000,null,null,null,"a"),
            Map.of(),Map.of(),BigDecimal.ZERO,BigDecimal.ZERO,"test","test");
        assertEquals(2148000000L,FinanceService.summarize(Collections.nCopies(2148,entry)).units());
    }
    FinanceService.Report salesReport(String doc){
        return FinanceService.summarize(query.ledger(doc).stream().map(m->mapper.convertValue(m,Entry.class)).toList());
    }
    @Test void differentCostsPerBatch(){
        run(INBOUND,"p",6);
        inv.execute(RESERVE,new Command("order",sku,"MAIN",2,new BigDecimal("15")),"test");
        for(String batch:List.of("a","a","b","b")){
            if(batch.equals("b") && query.ledger("p2").isEmpty()){
                inv.execute(INBOUND,new Command("p2",sku,"MAIN",6,new BigDecimal("20")),"test");
                assertEquals(new BigDecimal("8.00"),salesReport("order").cost());
            }
            inv.execute(OUTBOUND,new Command("order",sku,"MAIN",1,null,null,null,batch),"test");
        }
        var result=salesReport("order");
        assertEquals(2,result.shipments());assertEquals(new BigDecimal("22.55"),result.cost());
        assertEquals(new BigDecimal("7.45"),result.profit());assertEquals(new BigDecimal("145.45"),s().value());
    }
    @Test void twoEqualLengthLedgers(){
        run(INBOUND,"p",8);
        for(String id:List.of("A","B")){
            run(RESERVE,id,3);
            run(id.equals("A")?RELEASE:OUTBOUND,id,1);
            run(id.equals("A")?OUTBOUND:RELEASE,id,2);
        }
        for(String id:List.of("A","B")){
            var rows=query.ledger(id);
            assertEquals(3,rows.size());
            assertTrue(rows.stream().allMatch(m->id.equals(m.command().documentNo())));
            assertEquals(id.equals("A")?OUTBOUND:RELEASE,rows.get(0).action());
            for(int i=0;i<2;i++)assertEquals(rows.get(i+1).after(),rows.get(i).before());
        }
    }
    @Test void shipVersusCancel() throws Exception {
        run(INBOUND,"p",1);run(RESERVE,"order",1);
        var start=new CountDownLatch(1);
        var workers=Executors.newFixedThreadPool(2);
        try {
            var results=new ArrayList<Future<Integer>>();
            for(Action action:List.of(OUTBOUND,RELEASE)){
                results.add(workers.submit(()->{
                    start.await();
                    try{run(action,"order",1);return 200;}catch(Problem e){return e.status;}
                }));
            }
            start.countDown();
            int ship=results.get(0).get(15,TimeUnit.SECONDS),cancel=results.get(1).get(15,TimeUnit.SECONDS);
            assertTrue(ship==200&&cancel==409||ship==409&&cancel==200);
            assertEquals(0,s().reserved());assertEquals(2,query.ledger("order").size());
            assertEquals(ship==200?0:1,s().onHand());
            assertEquals(0,salesReport("order").revenue().compareTo(BigDecimal.valueOf(ship==200?8:0)));
        }finally{workers.shutdownNow();}
    }
    @Test void reverseTransfersWithHolds() throws Exception {
        run(INBOUND,"p",7);run(RESERVE,"a",2);
        inv.execute(INBOUND,new Command("p2",sku,"BOOTH",6,BigDecimal.valueOf(13)),"test");
        inv.execute(RESERVE,new Command("b",sku,"BOOTH",1,BigDecimal.TEN),"test");
        var start=new CountDownLatch(1);
        var workers=Executors.newFixedThreadPool(2);
        try{
            var one=workers.submit(()->{start.await();return run(TRANSFER,"toBooth",3);});
            var two=workers.submit(()->{start.await();return inv.execute(TRANSFER,new Command("toMain",sku,"BOOTH",2,null),"test");});
            start.countDown();one.get(15,TimeUnit.SECONDS);two.get(15,TimeUnit.SECONDS);
            var other=query.stock(sku,"BOOTH");
            assertEquals(6,s().onHand());assertEquals(7,other.onHand());
            assertEquals(2,s().reserved());assertEquals(1,other.reserved());
            assertEquals(new BigDecimal("134.00"),s().value().add(other.value()));
            assertEquals(2,query.ledger("toBooth").size());assertEquals(2,query.ledger("toMain").size());
        }finally{workers.shutdownNow();}
    }
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    static final String TEST_KEY=(UUID.randomUUID().toString()+UUID.randomUUID()).replace("-","");
    @org.springframework.test.context.DynamicPropertySource
    static void credentials(org.springframework.test.context.DynamicPropertyRegistry r){
        r.add("luna.trust",()->"sales:"+TEST_KEY+",gateway:"+TEST_KEY+",procurement:"+TEST_KEY);
    }
    int post(String caller,String op,Map<String,Object> body) throws Exception{
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/inventory/v1/"+op)
                .header("X-Service",caller).header("X-Luna-Key",TEST_KEY)
                .contentType("application/json").content(mapper.writeValueAsBytes(body)))
            .andReturn().getResponse().getStatus();
    }
    @Test void strictWireFields() throws Exception{
        run(INBOUND,"p",5);run(RESERVE,"order",2);
        var before=s();
        Map<String,Object> cmd=new HashMap<>(Map.of("documentNo","order","sku",sku,"warehouse","MAIN",
            "quantity",1,"unitPrice",-1,"requestId","ship"));
        assertEquals(400,post("sales","outbound",cmd));
        assertEquals(401,post("gateway","outbound",cmd));
        cmd.remove("unitPrice");cmd.put("quantity","1");
        assertEquals(400,post("sales","outbound",cmd));
        assertEquals(before,s());assertEquals(1,query.ledger("order").size());
        cmd.put("quantity",1);
        assertEquals(200,post("sales","outbound",cmd));
        cmd.remove("requestId");cmd.put("documentNo","count");cmd.put("expectedVersion",s().version());
        cmd.put("unitPrice",99);
        assertEquals(400,post("gateway","count",cmd));
        assertTrue(query.ledger("count").isEmpty());assertEquals(4,s().onHand());
        cmd.remove("expectedVersion");cmd.put("quantity","1");
        assertEquals(400,post("procurement","inbound",cmd));
        assertTrue(query.ledger("count").isEmpty());assertEquals(4,s().onHand());
    }
}
