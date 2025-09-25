package flightapp;

import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;

/**
 * Runs queries against a back-end database
 */
public class Query extends QueryAbstract {
  //
  // Canned queries
  //
  private static final String FLIGHT_CAPACITY_SQL = "SELECT capacity FROM Flights WHERE fid = ?";
  private PreparedStatement flightCapacityStmt;

  // Canned queries - Global Custom Tables (stores SQL commands into String)
  private static final String CLEAR_USERS_SQL = "DELETE FROM Users_kdoronio";
  private static final String CLEAR_RESERVATIONS_SQL = "DELETE FROM Reservations_kdoronio";

  private static final String GET_USERNAME_SQL = "SELECT * FROM Users_kdoronio WHERE username = ?";
  private static final String INSERT_USERNAME_SQL = "INSERT INTO Users_kdoronio (username, hashedPassword, balance)" +
      "Values(?, Cast(? AS VARBINARY(256)),?)";

  private static final String DIRECT_FLIGHT_SQL = "SELECT TOP (?) fid, day_of_month, carrier_id, flight_num, origin_city, dest_city, actual_time, capacity, price "
      +
      "FROM Flights " +
      "WHERE origin_city = ? " +
      "AND dest_city = ? " +
      "AND day_of_month = ? " +
      "AND canceled = 0 " +
      "ORDER BY actual_time ASC, fid ASC";

  private static final String INDIRECT_FLIGHT_SQL = "SELECT TOP (?) F1.fid AS fid_1, F1.day_of_month AS day_of_month_1, F1.carrier_id AS carrier_id_1, "
      +
      "F1.flight_num AS flight_num_1, F1.origin_city AS origin_city_1, F1.dest_city AS dest_city_1, " +
      "F1.actual_time AS actual_time_1, F1.capacity AS capacity_1, F1.price AS price_1, " +
      "F2.fid AS fid_2, F2.day_of_month AS day_of_month_2, F2.carrier_id AS carrier_id_2, " +
      "F2.flight_num AS flight_num_2, F2.origin_city AS origin_city_2, F2.dest_city AS dest_city_2, " +
      "F2.actual_time AS actual_time_2, F2.capacity AS capacity_2, F2.price AS price_2 " +
      "FROM Flights AS F1, Flights AS F2 " +
      "WHERE F1.origin_city = ? " +
      "AND F1.dest_city = F2.origin_city " +
      "AND F2.dest_city = ? " +
      "AND F1.day_of_month = ? " +
      "AND F1.day_of_month = F2.day_of_month " +
      "AND F1.canceled = 0 " +
      "AND F2.canceled = 0 " +
      "ORDER BY F1.actual_time + F2.actual_time ASC, F1.fid ASC, F2.fid ASC";

  private final String COUNT_USERS_RESERVATIONS_SQL = "SELECT COUNT(*) AS count " + 
    "FROM Reservations_kdoronio AS R, Flights as F " + 
    "WHERE R.username = ? " +
    "AND R.fid1 = F.fid " + 
    "AND F.day_of_month = ?";
  
  private final String COUNT_FLIGHT_RESERVATIONS_SQL = "SELECT COUNT(*) AS count " +
    "FROM Reservations_kdoronio AS R " + 
    "WHERE R.fid1 = ? " +
    "OR R.fid2 = ?";

  private final String COUNT_RESERVATIONS_SQL = "SELECT COUNT(*) AS count FROM Reservations_kdoronio AS R";
  private final String INSERT_RESERVATION_SQL = "INSERT INTO Reservations_kdoronio Values(?, ?, ?, ?, ?)";
  private final String FIND_RESERVATIONS_SQL = "SELECT * FROM Reservations_kdoronio AS R " +
    "WHERE R.res_id = ? " +
    "AND R.username = ? " +
    "AND R.paid = 0";
  private final String FIND_FLIGHT_SQL = "SELECT * FROM Flights WHERE fid = ?";
  private final String UPDATE_RESERVATION_SQL = "UPDATE Reservations_kdoronio SET paid = 1 WHERE res_id = ?";
  private final String UPDATE_USER_BALANCE_SQL= "UPDATE Users_kdoronio SET balance = ? WHERE username = ?";
  private final String GET_USER_RESERVATIONS_SQL = "SELECT * FROM Reservations_kdoronio AS R WHERE R.username = ? ORDER BY R.res_id ASC";

  // Instance variables -- Global Custom Fields
  private PreparedStatement clearUTable;
  private PreparedStatement clearRTable;

  private PreparedStatement getUsername;
  private PreparedStatement insertUsername;

  private boolean isLoggedIn;

  private PreparedStatement nonstopFlight;
  private PreparedStatement layoverFlight;

  private PreparedStatement countUsersReservations;
  private PreparedStatement countFlightReservations;
  private PreparedStatement countReservations;
  private PreparedStatement insertReservation;
  private PreparedStatement findReservations;
  private PreparedStatement findFlight;
  private PreparedStatement updateReservation;
  private PreparedStatement updateUserBalance;
  private PreparedStatement getUserReservation;
  ArrayList<Itinerary> itineraries = new ArrayList<Itinerary>(); // stores the collection of itenaries
  private String customer;
  private int customerBalance;

  protected Query() throws SQLException, IOException {
    isLoggedIn = false;
    customer = "";
    customerBalance = -1;
    prepareStatements();
  }

  /**
   * Clear the data in any custom tables created.
   * 
   * WARNING! Do not drop any tables and do not clear the flights table.
   */
  public void clearTables() {
    try {
      // Executes query, but since void no need to return anything
      clearRTable.executeUpdate();
      clearUTable.executeUpdate();
    } catch (Exception e) {
      e.printStackTrace();
    }
  }

  /*
   * prepare all the SQL statements in this method.
   */
  private void prepareStatements() throws SQLException {
    flightCapacityStmt = conn.prepareStatement(FLIGHT_CAPACITY_SQL);
    // Pre-compiles SQL statement to prevent SQL Injection
    clearUTable = conn.prepareStatement(CLEAR_USERS_SQL);
    clearRTable = conn.prepareStatement(CLEAR_RESERVATIONS_SQL);
    getUsername = conn.prepareStatement(GET_USERNAME_SQL);
    insertUsername = conn.prepareStatement(INSERT_USERNAME_SQL);
    nonstopFlight = conn.prepareStatement(DIRECT_FLIGHT_SQL);
    layoverFlight = conn.prepareStatement(INDIRECT_FLIGHT_SQL);
    countUsersReservations = conn.prepareStatement(COUNT_USERS_RESERVATIONS_SQL);
    countFlightReservations = conn.prepareStatement(COUNT_FLIGHT_RESERVATIONS_SQL);
    countReservations = conn.prepareStatement(COUNT_RESERVATIONS_SQL);
    insertReservation = conn.prepareStatement(INSERT_RESERVATION_SQL);
    findReservations = conn.prepareStatement(FIND_RESERVATIONS_SQL);
    findFlight = conn.prepareStatement(FIND_FLIGHT_SQL);
    updateReservation = conn.prepareStatement(UPDATE_RESERVATION_SQL);
    updateUserBalance = conn.prepareStatement(UPDATE_USER_BALANCE_SQL);
    getUserReservation = conn.prepareStatement(GET_USER_RESERVATIONS_SQL);
  }

  /**
   * Takes a user's username and password and attempts to log the user in.
   *
   * @param username user's username
   * @param password user's password
   *
   * @return If someone has already logged in, then return "User already logged
   *         in\n". For all
   *         other errors, return "Login failed\n". Otherwise, return "Logged in
   *         as [username]\n".
   */
  public String transaction_login(String username, String password) {
    if (isLoggedIn) { // someone has already logged in
      return "User already logged in\n";
    }
    try {
      getUsername.clearParameters(); // clear old data
      getUsername.setString(1, username); // sets first parameter input to username
      ResultSet usernameTable = getUsername.executeQuery(); // get username and store into table

      if (!usernameTable.next()) { // no username in database
        return "Login failed\n";
      }
      // Since user is already added to database, then user has an associated encoded
      // password (saltAndHashPassword) in bytes
      byte[] encodedPassword = usernameTable.getBytes("hashedPassword"); // get username's password
      int balance = usernameTable.getInt("balance");
      // Decode encodedPassword and check if password matches user input
      if (!PasswordUtils.plaintextMatchesSaltedHash(password, encodedPassword)) { // password matches
        return "Login failed\n";
      } else {
        this.isLoggedIn = true;
        this.customer = username;
        this.customerBalance = balance;
        this.itineraries = null; // new user starts with an empty intinerary 

        return "Logged in as " + username + "\n";
      }
    } catch (Exception e) {
      return "Login failed\n";
    }
  }

  /**
   * Creates a new user within the system.
   *
   * @param username   new user's username. User names are unique within the
   *                   system.
   * @param password   new user's password.
   * @param initAmount initial amount to deposit into the user's account, should
   *                   be >= 0 (failure
   *                   otherwise).
   *
   * @return either "Created user {@code username}\n" or "Failed to create user\n"
   *         if failed.
   */
  public String transaction_createCustomer(String username, String password, int initAmount) {
    try {
      if (initAmount < 0) { // new users can't have a negative initial balance
          return "Failed to create user\n";
      }

      getUsername.clearParameters(); // Clears parameters from previous use
      // Sets the first parameter (the first "?") to the value of the variable
      // "username"
      getUsername.setString(1, username);
      // Executes the query and stores the ResultSet in the variable usernameTable
      ResultSet usernameTable = getUsername.executeQuery();

      // Checks if duplicate username already exists in table
      if (usernameTable.next()) {
          return "Failed to create user\n";
      }

      // Add new valid user to Users
      insertUsername.clearParameters();
      insertUsername.setString(1, username); // set first field to username
      // set second field to combined salt and hash password
      insertUsername.setBytes(2, PasswordUtils.saltAndHashPassword(password));
      insertUsername.setInt(3, initAmount); // set third field to initial amount
      insertUsername.executeUpdate();

      return "Created user " + username + "\n";

  } catch (Exception e) {
      e.printStackTrace();
      return "Failed to create user\n";
  }
  }

  /**
   * Searches for flights, according to user-specified origin, destination, and
   * other parameters.
   *
   * Searches for flights from the given origin city to the given destination
   * city, on the given day of the month. If {@code directFlight} is true, it only
   * searches for
   * direct flights, otherwise is searches for direct flights and flights with two
   * "hops." Only
   * searches for up to the number of itineraries given by
   * {@code numberOfItineraries}.
   *
   * The results are sorted based on total flight time.
   *
   * @param originCity
   * @param destinationCity
   * @param directFlight        if true, then only search for direct flights,
   *                            otherwise include indirect flights as well
   * @param dayOfMonth
   * @param numberOfItineraries number of itineraries to return, must be positive
   *
   * @return If no itineraries were found, return "No flights match your
   *         selection\n". If an error occurs, then return "Failed to search\n".
   *
   *         Otherwise, the sorted itineraries printed in the following format:
   *
   *         Itinerary [itinerary number]: [number of flights] flight(s), [total
   *         flight time] minutes\n [first flight in itinerary]\n ... [last flight
   *         in
   *         itinerary]\n
   *
   *         Each flight should be printed using the same format as in the
   *         {@code Flight} class.
   *         Itinerary numbers in each search should always start from 0 and
   *         increase by 1.
   *
   * @see Query.Flight#toString()
   */
  public String transaction_search(String originCity, String destinationCity,
      boolean directFlight, int dayOfMonth,
      int numberOfItineraries) {

    this.itineraries = new ArrayList<>();

    // User passes in invalid data
    if (numberOfItineraries < 0 || dayOfMonth < 0 || dayOfMonth > 31) {
      return "Failed to search\n";
    }
    StringBuffer sb = new StringBuffer();
    try {

      // Associate the passed in fields to the SQL command
      nonstopFlight.clearParameters();
      nonstopFlight.setInt(1, numberOfItineraries);
      nonstopFlight.setString(2, originCity);
      nonstopFlight.setString(3, destinationCity);
      nonstopFlight.setInt(4, dayOfMonth);

      ResultSet rs = nonstopFlight.executeQuery(); // get the table with matching fields

      // get all the direct itineraries that match passed in values up til number of itineraries
      for (int i = 0; i < numberOfItineraries && rs.next(); i++) {
        Flight f = new Flight(
            rs.getInt("fid"),
            rs.getInt("day_of_month"),
            rs.getString("carrier_id"),
            rs.getString("flight_num"),
            rs.getString("origin_city"),
            rs.getString("dest_city"),
            rs.getInt("actual_time"),
            rs.getInt("capacity"),
            rs.getInt("price"));
        itineraries.add(new Itinerary(f)); // Add record to flight collection
      }
      // User wants to include indirect flights if space for more itineraries
      if (!directFlight && itineraries.size() < numberOfItineraries) {
        layoverFlight.clearParameters();
        layoverFlight.setInt(1, numberOfItineraries - itineraries.size());
        layoverFlight.setString(2, originCity);
        layoverFlight.setString(3, destinationCity);
        layoverFlight.setInt(4, dayOfMonth);
        rs = layoverFlight.executeQuery();

        for (int i = itineraries.size(); i < numberOfItineraries && rs.next(); i++) {
          Flight f1 = new Flight( // first hop
              rs.getInt("fid_1"),
              rs.getInt("day_of_month_1"),
              rs.getString("carrier_id_1"),
              rs.getString("flight_num_1"),
              rs.getString("origin_city_1"),
              rs.getString("dest_city_1"),
              rs.getInt("actual_time_1"),
              rs.getInt("capacity_1"),
              rs.getInt("price_1"));

          Flight f2 = new Flight( // second hop
              rs.getInt("fid_2"),
              rs.getInt("day_of_month_2"),
              rs.getString("carrier_id_2"),
              rs.getString("flight_num_2"),
              rs.getString("origin_city_2"),
              rs.getString("dest_city_2"),
              rs.getInt("actual_time_2"),
              rs.getInt("capacity_2"),
              rs.getInt("price_2"));
          itineraries.add(new Itinerary(f1, f2));
        }
      }

      if (itineraries.isEmpty()) { // No flights available for user's passed in values
        return "No flights match your selection\n";
      }

      Collections.sort(itineraries); // Sort direct flights first then indirect flights

      for (int i = 0; i < itineraries.size(); i++) {
        Itinerary current = itineraries.get(i); // iterate through itineraries
        sb.append("Itinerary " + i + ": " + current.numFlights() + " flight(s), " + current.duration + " minutes\n");
        sb.append(current.f1.toString() + "\n");

        if (!current.isDirectFlight) {
          sb.append(current.f2.toString() + "\n");
        }
      }
      return sb.toString();
    } catch (SQLException e) {
      return "Failed to search\n";
    }
  }

 
  public String transaction_book(int itineraryId) {
    if (!this.isLoggedIn) {
      return "Cannot book reservations, not logged in\n";
    }
    if (this.itineraries == null || this.itineraries.size() <= itineraryId) {
      return "No such itinerary " + itineraryId + "\n";
    }
  try {
      conn.setAutoCommit(false);
      
      countUsersReservations.clearParameters();
      countUsersReservations.setString(1, this.customer);
      countUsersReservations.setInt(2, this.itineraries.get(itineraryId).f1.dayOfMonth);
      ResultSet rs = countUsersReservations.executeQuery();
      rs.next();
      int count = rs.getInt("count");
      rs.close();
      
      if (count != 0) {
          conn.rollback();
          conn.setAutoCommit(true);
          return "You cannot book two flights in the same day\n";
      }
      
      int fidF1 = this.itineraries.get(itineraryId).f1.fid;
      countFlightReservations.clearParameters();
      countFlightReservations.setInt(1, fidF1);
      countFlightReservations.setInt(2, fidF1);
      rs = countFlightReservations.executeQuery();
      rs.next();
      count = rs.getInt("count");
      rs.close();
      
      if (count >= checkFlightCapacity(fidF1)) {
          conn.rollback();
          conn.setAutoCommit(true);
          return "Booking failed\n";
      }
      
      int fidF2 = -1;
      if (!this.itineraries.get(itineraryId).isDirectFlight) {
        fidF2 = this.itineraries.get(itineraryId).f2.fid;
          countFlightReservations.clearParameters();
          countFlightReservations.setInt(1, fidF2);
          countFlightReservations.setInt(2, fidF2);
          rs = countFlightReservations.executeQuery();
          rs.next();
          count = rs.getInt("count");
          rs.close();
          
          if (count >= checkFlightCapacity(fidF2)) {
              conn.rollback();
              conn.setAutoCommit(true);
              return "Booking failed\n";
          }
      }

      // Generate the reservation ID within the transaction
      countReservations.clearParameters();
      rs = countReservations.executeQuery();
      rs.next();
      int reservationId = rs.getInt("count") + 1;
      rs.close();
      
      insertReservation.clearParameters();
      insertReservation.setInt(1, reservationId);
      insertReservation.setInt(2, 0);
      insertReservation.setString(3, this.customer);
      insertReservation.setInt(4, fidF1);

      if (this.itineraries.get(itineraryId).isDirectFlight) {
        insertReservation.setNull(5, java.sql.Types.INTEGER); // FROM OH
      } else {
        insertReservation.setInt(5, fidF2);
      }
      insertReservation.executeUpdate();
      
      conn.commit();
      conn.setAutoCommit(true);
      return "Booked flight(s), reservation ID: " + reservationId + "\n";
  } catch (SQLException e) {
      e.printStackTrace();
      try {
          conn.rollback();
          conn.setAutoCommit(true);
          if (isDeadlock(e)) {
              return transaction_book(itineraryId);
          }
      } catch (SQLException ee) {
          return "Booking failed\n";
      }
      return "Booking failed\n";
  }
  }

  /* See QueryAbstract.java for javadoc */
  public String transaction_pay(int reservationId) {
    if (!this.isLoggedIn) {
      return "Cannot pay, not logged in\n";
    }
    try {
      conn.setAutoCommit(false);

      findReservations.clearParameters();
      findReservations.setInt(1, reservationId);
      findReservations.setString(2, this.customer);
      ResultSet rs = findReservations.executeQuery();

      if (!rs.next()) {
        rs.close();
        conn.rollback();
        conn.setAutoCommit(true);
        return "Cannot find unpaid reservation " + reservationId + " under user: " + this.customer + "\n";
      }

      int fid1 = rs.getInt("fid1");
      int fid2 = rs.getInt("fid2"); // 0 if null
      rs.close();
      int price = 0;

      findFlight.clearParameters();
      findFlight.setInt(1, fid1);
      rs = findFlight.executeQuery();

      rs.next();

      price += rs.getInt("price");
      rs.close();

      if (fid2 != 0) { 
        findFlight.clearParameters();
        findFlight.setInt(1, fid2);
        rs = findFlight.executeQuery();

        rs.next();

        price += rs.getInt("price");
        findFlight.close();
      }

      if (this.customerBalance < price) {
        conn.rollback();
        conn.setAutoCommit(true);
        return "User has only " + this.customerBalance + " in account but itinerary costs " + price + "\n";
      }

      updateReservation.clearParameters();
      updateReservation.setInt(1, reservationId);
      updateReservation.executeUpdate();

      this.customerBalance -= price;

      updateUserBalance.clearParameters();
      updateUserBalance.setInt(1, this.customerBalance);
      updateUserBalance.setString(2, this.customer);
      updateUserBalance.executeUpdate();

      conn.commit();

      conn.setAutoCommit(true);
      return "Paid reservation: " + reservationId + " remaining balance: " + this.customerBalance + "\n";

    } catch (SQLException e) {
      try {
        conn.rollback();
        conn.setAutoCommit(true);
      } catch (SQLException ee) {
      }
      e.printStackTrace();
      if (isDeadlock(e)) {
        return transaction_pay(reservationId);
      }
      return "Failed to pay for reservation " + reservationId + "\n";
    }
  }

  /* See QueryAbstract.java for javadoc */
  public String transaction_reservations() {
    if (!this.isLoggedIn)
      return "Cannot view reservations, not logged in\n";

    try {
      getUserReservation.clearParameters();
      getUserReservation.setString(1, this.customer);
      ResultSet rs = getUserReservation.executeQuery();

      StringBuilder stringBuilder = new StringBuilder();
      while (rs.next()) {
        int fid1 = rs.getInt("fid1");
        int fid2 = rs.getInt("fid2");

        stringBuilder.append("Reservation " + rs.getInt("res_id") + " paid: " + (rs.getInt("paid") == 1) + ":\n");
        findFlight.clearParameters();
        findFlight.setInt(1, fid1);
        ResultSet flights = findFlight.executeQuery();
        flights.next();
        Flight fl_1 = new Flight(flights.getInt("fid"),
        flights.getInt("day_of_month"),
        flights.getString("carrier_id"),
        flights.getString("flight_num"),
        flights.getString("origin_city"),
        flights.getString("dest_city"),
        flights.getInt("actual_time"),
        flights.getInt("capacity"),
        flights.getInt("price"));

        flights.close();
        stringBuilder.append(fl_1.toString() + "\n");

        if (fid2 != 0) {
          findFlight.clearParameters();
          findFlight.setInt(1, fid2);
          flights = findFlight.executeQuery();
          flights.next();
          Flight fl2 = new Flight(flights.getInt("fid"),
          flights.getInt("day_of_month"),
          flights.getString("carrier_id"),
          flights.getString("flight_num"),
          flights.getString("origin_city"),
          flights.getString("dest_city"),
          flights.getInt("actual_time"),
          flights.getInt("capacity"),
          flights.getInt("price"));

          flights.close();
          stringBuilder.append(fl2.toString() + "\n");
        }

      }
      rs.close();

      if (stringBuilder.toString().length() == 0) {
        return "No reservations found\n";
      }

      return stringBuilder.toString();
    } catch (SQLException e) {
      e.printStackTrace();
      return "Failed to retrieve reservations\n";
    }
  }

  /**
   * Example utility function that uses prepared statements
   */
  private int checkFlightCapacity(int fid) throws SQLException {
    flightCapacityStmt.clearParameters();
    flightCapacityStmt.setInt(1, fid);

    ResultSet results = flightCapacityStmt.executeQuery();
    results.next();
    int capacity = results.getInt("capacity");
    results.close();

    return capacity;
  }

  /**
   * Utility function to determine whether an error was caused by a deadlock
   */
  private static boolean isDeadlock(SQLException e) {
    return e.getErrorCode() == 1205;
  }

  class Itinerary implements Comparable<Object> { // need class to use compare
    public boolean isDirectFlight;
    public int duration;
    public Flight f1;
    public Flight f2;

    Itinerary(Flight f1) { // direct flight
      this.f1 = f1;
      isDirectFlight = true;
      duration = f1.time;
    }

    Itinerary(Flight f1, Flight f2) { // indirect flights
      this.f1 = f1;
      this.f2 = f2;
      isDirectFlight = false;
      duration = f1.time + f2.time; // combined time
    }

    public int numFlights() {
      if (isDirectFlight) {
        return 1; // no hops
      } else {
        return 2; // one hop
      }
    }

    @Override
    public int compareTo(Object o) {
      Itinerary i = (Itinerary) o;
      if (this.duration != i.duration) {
        return Integer.compare(this.duration, i.duration);
      }

      if (this.isDirectFlight && !i.isDirectFlight) {
        return 1;
      }

      if (!this.isDirectFlight && i.isDirectFlight) {
        return -1;
      }

      if (this.isDirectFlight && i.isDirectFlight) {
        return Integer.compare(this.f1.fid, i.f1.fid);
      }

      if (this.f1.fid != i.f1.fid) {
        return Integer.compare(this.f1.fid, i.f1.fid);
      } else {
        return Integer.compare(this.f2.fid, i.f2.fid);
      }
    }
  }

  /**
   * A class to store information about a single flight
   *
   */
  class Flight {
    public int fid;
    public int dayOfMonth;
    public String carrierId;
    public String flightNum;
    public String originCity;
    public String destCity;
    public int time;
    public int capacity;
    public int price;

    Flight(int id, int day, String carrier, String fnum, String origin, String dest, int tm,
        int cap, int pri) {
      fid = id;
      dayOfMonth = day;
      carrierId = carrier;
      flightNum = fnum;
      originCity = origin;
      destCity = dest;
      time = tm;
      capacity = cap;
      price = pri;
    }

    @Override
    public String toString() {
      return "ID: " + fid + " Day: " + dayOfMonth + " Carrier: " + carrierId + " Number: "
          + flightNum + " Origin: " + originCity + " Dest: " + destCity + " Duration: " + time
          + " Capacity: " + capacity + " Price: " + price;
    }
  }
}
