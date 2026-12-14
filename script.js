
const countInput = document.getElementById("count");
const studentForms = document.getElementById("studentForms");
const generateBtn = document.getElementById("generateBtn");
const calculateBtn = document.getElementById("calculateBtn");
const result = document.getElementById("result");

generateBtn.addEventListener("click", () => {
    const count = Number(countInput.value);

    if (!Number.isInteger(count) || count < 1 || count > 100) {
        alert("Enter a number between 1 and 100.");
        return;
    }

    studentForms.innerHTML = "";

    for (let i = 0; i < count; i++) {
        studentForms.innerHTML += `
            <div class="student-card">
                <h3>Student ${i + 1}</h3>

                <label>Student Name</label>
                <input type="text" id="name${i}" required>

                <label>Subject 1 Marks</label>
                <input type="number" id="m1_${i}" min="0" max="100" required>

                <label>Subject 2 Marks</label>
                <input type="number" id="m2_${i}" min="0" max="100" required>

                <label>Subject 3 Marks</label>
                <input type="number" id="m3_${i}" min="0" max="100" required>
            </div>
        `;
    }

    calculateBtn.hidden = false;
    result.innerHTML = "<h2>Student Rank List</h2><p>Enter marks and generate the rank list.</p>";
});

calculateBtn.addEventListener("click", async () => {
    const count = Number(countInput.value);
    const formData = new URLSearchParams();

    formData.append("count", count);

    for (let i = 0; i < count; i++) {
        const name = document.getElementById(`name${i}`).value.trim();
        const m1 = document.getElementById(`m1_${i}`).value;
        const m2 = document.getElementById(`m2_${i}`).value;
        const m3 = document.getElementById(`m3_${i}`).value;

        if (!name || m1 === "" || m2 === "" || m3 === "") {
            alert(`Please complete all details for Student ${i + 1}.`);
            return;
        }

        for (const mark of [m1, m2, m3]) {
            const value = Number(mark);

            if (!Number.isInteger(value) || value < 0 || value > 100) {
                alert(`Student ${i + 1}: Marks must be between 0 and 100.`);
                return;
            }
        }

        formData.append(`name${i}`, name);
        formData.append(`m1_${i}`, m1);
        formData.append(`m2_${i}`, m2);
        formData.append(`m3_${i}`, m3);
    }

    try {
        const response = await fetch("/process", {
            method: "POST",
            headers: {
                "Content-Type": "application/x-www-form-urlencoded"
            },
            body: formData.toString()
        });

        const data = await response.json();

        if (!response.ok) {
            throw new Error(data.error || "Unable to calculate results.");
        }

        displayResults(data.students);

    } catch (error) {
        result.innerHTML = `<p class="error">${error.message}</p>`;
    }
});

function displayResults(students) {
    let html = `
        <h2>Student Rank List</h2>
        <table>
            <thead>
                <tr>
                    <th>Rank</th>
                    <th>Name</th>
                    <th>Sub 1</th>
                    <th>Sub 2</th>
                    <th>Sub 3</th>
                    <th>Total</th>
                    <th>Average</th>
                    <th>Grade</th>
                </tr>
            </thead>
            <tbody>
    `;

    students.forEach(student => {
        html += `
            <tr>
                <td>${student.rank}</td>
                <td>${escapeHTML(student.name)}</td>
                <td>${student.m1}</td>
                <td>${student.m2}</td>
                <td>${student.m3}</td>
                <td>${student.total}</td>
                <td>${student.average.toFixed(2)}</td>
                <td>${student.grade}</td>
            </tr>
        `;
    });

    html += "</tbody></table>";
    result.innerHTML = html;
}

function escapeHTML(value) {
    return value.replace(/[&<>"']/g, char => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    })[char]);
}
