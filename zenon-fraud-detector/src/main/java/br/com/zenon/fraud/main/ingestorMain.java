package br.com.zenon.fraud.main;

import br.com.zenon.fraud.Transaction;
import br.com.zenon.fraud.TransactionIngestor;
import br.com.zenon.fraud.config.ConnectionFactory;
import br.com.zenon.fraud.repository.TransactionSQLRepository;

import java.io.IOException;
import java.util.List;

public class ingestorMain {

    private static final String ARQUIVO = "data/PS_20174392719_1491204439457_log.csv";

    void main() throws IOException {

        TransactionIngestor ingestor = new TransactionIngestor(ARQUIVO);
        TransactionSQLRepository repository = new TransactionSQLRepository();

        long iniList = System.nanoTime();

        List<Transaction> transacoes = ingestor.getLista();

        IO.println("Iniciado a inserção no BD...");

        repository.saveAll(transacoes);

        IO.println("Finalizado a inserção no BD!");
        long fimList = System.nanoTime();
        IO.println("  Tempo de ingestão no BD - SQL (1x): " + (fimList - iniList) + " ns");
    }
}
