package br.com.zenon.fraud.repository;

import br.com.zenon.fraud.Transaction;
import br.com.zenon.fraud.TransactionCustomer;
import br.com.zenon.fraud.TransactionType;
import br.com.zenon.fraud.config.ConnectionFactory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

public class TransactionSQLRepository implements TransactionRepository {

    private static final int JDB_BATCH_SIZE = 1_000;

    @Override
    public Optional<Transaction> findByOriginName(String originName) {
        String sql = """
                SELECT id, step, type, amount, name_orig, old_balance_org, new_balance_orig,\s
                name_dest, old_balance_dest, new_balance_dest, is_fraud, is_flagged_fraud\s
                FROM TRANSACTIONS WHERE name_orig = ?
                ORDER BY step
                LIMIT 1
                """;

        try (Connection connection = ConnectionFactory.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, originName);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    Transaction transaction = mapResultSetToTransaction(rs);
                    return Optional.of(transaction);
                } else {
                    IO.println("Transação não encontrada para origin: " + originName);
                    return Optional.empty();
                }

            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void save(Transaction transaction) {
        String sql = """
                INSERT INTO TRANSACTIONS
                (step, type, amount, name_orig, old_balance_org, new_balance_orig,
                name_dest, old_balance_dest, new_balance_dest, is_fraud, is_flagged_fraud)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = ConnectionFactory.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, transaction.step());
            ps.setString(2, transaction.type().name());
            ps.setBigDecimal(3, transaction.amount());
            ps.setString(4, transaction.origin().name());
            ps.setBigDecimal(5, transaction.origin().oldBalance());
            ps.setBigDecimal(6, transaction.origin().newBalance());
            ps.setString(7, transaction.recipient().name());
            ps.setBigDecimal(8, transaction.recipient().oldBalance());
            ps.setBigDecimal(9, transaction.recipient().newBalance());
            ps.setBoolean(10, transaction.isFraud());
            ps.setBoolean(11, transaction.isFlaggedFraud());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao salvar transação", e);
        }
    }

    private Transaction mapResultSetToTransaction(ResultSet rs) {
        try {
            return new Transaction(
                    rs.getInt("step"),
                    TransactionType.valueOf(rs.getString("type")),
                    rs.getBigDecimal("amount"),
                    new TransactionCustomer(
                            rs.getString("name_orig"),
                            rs.getBigDecimal("old_balance_org"),
                            rs.getBigDecimal("new_balance_orig")),
                    new TransactionCustomer(
                            rs.getString("name_dest"),
                            rs.getBigDecimal("old_balance_dest"),
                            rs.getBigDecimal("new_balance_dest")),
                    rs.getBoolean("is_fraud"),
                    rs.getBoolean("is_flagged_fraud")
            );

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }

    }


    public void saveAll(List<Transaction> transactions) {

        String sql = """
                INSERT INTO TRANSACTIONS
                (step, type, amount, name_orig, old_balance_org, new_balance_orig,
                name_dest, old_balance_dest, new_balance_dest, is_fraud, is_flagged_fraud)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = ConnectionFactory.getConnection()) {
            connection.setAutoCommit(false);

            int count = 0;

            try (PreparedStatement ps = connection.prepareStatement(sql)) {

                for (Transaction transaction : transactions) {
                    ps.setInt(1, transaction.step());
                    ps.setString(2, transaction.type().name());
                    ps.setBigDecimal(3, transaction.amount());
                    ps.setString(4, transaction.origin().name());
                    ps.setBigDecimal(5, transaction.origin().oldBalance());
                    ps.setBigDecimal(6, transaction.origin().newBalance());
                    ps.setString(7, transaction.recipient().name());
                    ps.setBigDecimal(8, transaction.recipient().oldBalance());
                    ps.setBigDecimal(9, transaction.recipient().newBalance());
                    ps.setBoolean(10, transaction.isFraud());
                    ps.setBoolean(11, transaction.isFlaggedFraud());

                    IO.println("Adicionando nova transação no batch: " + transaction.step() + " / " + transaction.amount());

                    ps.addBatch();
                    count++;

                    if (count % JDB_BATCH_SIZE == 0) {
                        IO.println("Executando batch...");

                        ps.executeBatch();
                        connection.commit();
                    }
                }

                IO.println("Executando batch final...");

                ps.executeBatch();
                connection.commit();
                connection.setAutoCommit(true);

            } catch(SQLException e){
                try {
                    connection.rollback();
                } catch (SQLException ex) {
                    throw new RuntimeException("Erro ao executar rollback", ex);
                }
                throw new RuntimeException("Erro ao salvar transação", e);
            }

        } catch (SQLException e) {
            throw new RuntimeException("Erro na conexão com o BD...", e);
        }
    }
}
