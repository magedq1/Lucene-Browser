package org.example

import org.apache.lucene.analysis.standard.StandardAnalyzer
import org.apache.lucene.index.DirectoryReader
import org.apache.lucene.queryparser.classic.QueryParser
import org.apache.lucene.search.IndexSearcher
import org.apache.lucene.store.FSDirectory
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.io.File
import javax.swing.*
import javax.swing.table.DefaultTableModel

class LuceneBrowser : JFrame("Kotlin Lucene Browser") {
    private val indexPathField = JTextField()
    private val queryField = JTextField()
    private val searchButton = JButton("Search")
    private val browseButton = JButton("Browse...")
    private val openIndexButton = JButton("Open Index")
    private val infoLabel = JLabel("No index loaded.")
    private val tableModel = DefaultTableModel(arrayOf("Doc ID", "Score", "Preview"), 0)
    private val resultsTable = JTable(tableModel)

    private var directoryReader: DirectoryReader? = null
    private var indexSearcher: IndexSearcher? = null
    private val analyzer = StandardAnalyzer()

    init {
        defaultCloseOperation = EXIT_ON_CLOSE
        size = Dimension(900, 600)
        layout = BorderLayout()

        createUI()
    }

    private fun createUI() {
        // Top Panel: Index Selection
        val topPanel = JPanel()
        topPanel.layout = BoxLayout(topPanel, BoxLayout.X_AXIS)
        topPanel.border = BorderFactory.createTitledBorder("Index Location")
        
        indexPathField.maximumSize = Dimension(Int.MAX_VALUE, 30)
        
        topPanel.add(Box.createHorizontalStrut(5))
        topPanel.add(indexPathField)
        topPanel.add(Box.createHorizontalStrut(5))
        topPanel.add(browseButton)
        topPanel.add(Box.createHorizontalStrut(5))
        topPanel.add(openIndexButton)
        topPanel.add(Box.createHorizontalStrut(5))

        // Search Panel
        val searchPanel = JPanel()
        searchPanel.layout = BoxLayout(searchPanel, BoxLayout.X_AXIS)
        searchPanel.border = BorderFactory.createTitledBorder("Search")

        queryField.maximumSize = Dimension(Int.MAX_VALUE, 30)
        queryField.addActionListener { search() }

        searchPanel.add(Box.createHorizontalStrut(5))
        searchPanel.add(queryField)
        searchPanel.add(Box.createHorizontalStrut(5))
        searchPanel.add(searchButton)
        searchPanel.add(Box.createHorizontalStrut(5))

        // Status Panel
        val statusPanel = JPanel(BorderLayout())
        statusPanel.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
        statusPanel.add(infoLabel, BorderLayout.CENTER)

        // North Container
        val northContainer = JPanel()
        northContainer.layout = BoxLayout(northContainer, BoxLayout.Y_AXIS)
        northContainer.add(topPanel)
        northContainer.add(statusPanel)
        northContainer.add(searchPanel)

        add(northContainer, BorderLayout.NORTH)

        // Center Panel: Results
        resultsTable.fillsViewportHeight = true
        // Set column widths
        resultsTable.columnModel.getColumn(0).maxWidth = 80 // Doc ID
        resultsTable.columnModel.getColumn(1).maxWidth = 80 // Score
        
        val scrollPane = JScrollPane(resultsTable)
        add(scrollPane, BorderLayout.CENTER)

        // Actions
        browseButton.addActionListener {
            val chooser = JFileChooser()
            chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                indexPathField.text = chooser.selectedFile.absolutePath
                openIndex()
            }
        }

        openIndexButton.addActionListener { openIndex() }
        searchButton.addActionListener { search() }

        resultsTable.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 2) {
                    val row = resultsTable.selectedRow
                    if (row != -1) {
                        val docId = tableModel.getValueAt(row, 0).toString().toIntOrNull()
                        if (docId != null) {
                            showDocDetails(docId)
                        }
                    }
                }
            }
        })
    }

    private fun openIndex() {
        val path = indexPathField.text.trim()
        if (path.isEmpty()) return

        try {
            val dir = FSDirectory.open(File(path).toPath())
            directoryReader = DirectoryReader.open(dir)
            indexSearcher = IndexSearcher(directoryReader)
            
            val numDocs = directoryReader!!.numDocs()
            infoLabel.text = "Index Loaded. Total Documents: $numDocs"
            JOptionPane.showMessageDialog(this, "Index loaded successfully.\nDocs: $numDocs")
        } catch (e: Exception) {
            JOptionPane.showMessageDialog(this, "Error opening index:\n${e.message}", "Error", JOptionPane.ERROR_MESSAGE)
            e.printStackTrace()
        }
    }

    private fun search() {
        val queryStr = queryField.text.trim()
        if (queryStr.isEmpty()) return
        if (indexSearcher == null) {
            JOptionPane.showMessageDialog(this, "Please open an index first.")
            return
        }

        try {
            // Default field is "content" - user can override with field:value syntax
            val parser = QueryParser("content", analyzer)
            val query = parser.parse(queryStr)
            
            val topDocs = indexSearcher!!.search(query, 50)
            
            // Clear table
            tableModel.rowCount = 0
            
            for (scoreDoc in topDocs.scoreDocs) {
                val docId = scoreDoc.doc
                val doc = indexSearcher!!.doc(docId)
                
                // Find a preview field
                var preview = ""
                for (field in doc.fields) {
                    val value = field.stringValue()
                    if (value != null && value.isNotBlank()) {
                         preview = "${field.name()}: $value"
                         break
                    }
                }
                if (preview.length > 100) preview = preview.substring(0, 100) + "..."
                
                tableModel.addRow(arrayOf(docId, String.format("%.2f", scoreDoc.score), preview))
            }
            
            if (topDocs.totalHits.value == 0L) {
                 infoLabel.text = "No results found."
            } else {
                 infoLabel.text = "Found ${topDocs.totalHits.value} hits."
            }

        } catch (e: Exception) {
            JOptionPane.showMessageDialog(this, "Search Error:\n${e.message}", "Error", JOptionPane.ERROR_MESSAGE)
        }
    }

    private fun showDocDetails(docId: Int) {
        if (directoryReader == null) return
        
        try {
            val doc = directoryReader!!.document(docId)
            val sb = StringBuilder()
            sb.append("Document ID: $docId\n")
            sb.append("--------------------------------------------------\n")
            
            for (field in doc.fields) {
                sb.append("[${field.name()}]: ${field.stringValue()}\n\n")
            }
            
            val textArea = JTextArea(sb.toString())
            textArea.isEditable = false
            textArea.lineWrap = true
            textArea.wrapStyleWord = true
            
            val scroll = JScrollPane(textArea)
            scroll.preferredSize = Dimension(600, 400)
            
            JOptionPane.showMessageDialog(this, scroll, "Document Details", JOptionPane.PLAIN_MESSAGE)
            
        } catch (e: Exception) {
            JOptionPane.showMessageDialog(this, "Error reading doc:\n${e.message}")
        }
    }
}

fun main() {
    SwingUtilities.invokeLater {
        val app = LuceneBrowser()
        app.isVisible = true
    }
}
